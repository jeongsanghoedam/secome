package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.WebPushProperties;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import io.livekit.server.AccessToken;
import io.livekit.server.CanPublish;
import io.livekit.server.CanSubscribe;
import io.livekit.server.RoomJoin;
import io.livekit.server.RoomName;
import io.livekit.server.RoomServiceClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import livekit.LivekitModels;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import retrofit2.Response;

@Service
@RequiredArgsConstructor
public class MeetingJoinService {

    private static final int MAX_PARTICIPANTS = 10;

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final SessionRepository sessionRepository;
    private final RoomServiceClient roomServiceClient;
    private final WebPushProperties webPushProperties;

    @Value("${livekit.url}")
    private String livekitUrl;
    @Value("${livekit.api-key}")
    private String apiKey;
    @Value("${livekit.api-secret}")
    private String apiSecret;

    public MeetingJoinResult join(Long meetingId, Long memberId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(MeetingNotFoundException::new);
        if (hasClosed(meeting)) {
            throw new MeetingNotFoundException();
        }
        MeetingParticipant me = meetingParticipantRepository.findByMeetingId(meetingId).stream()
                .filter(participant -> participant.getMemberId().equals(memberId))
                .findFirst()
                .orElseThrow(NotInvitedException::new);
        if (isBeforeJoinWindow(meeting)) {
            throw new MeetingNotOpenException();
        }

        String roomName = meetingId.toString();
        String identity = memberId.toString();
        ensureCapacity(roomName, identity);

        if (isJoinClosedNow(meetingId)) {
            throw new MeetingNotFoundException();
        }

        String token = issueAccessToken(roomName, identity, me.getRole());
        return new MeetingJoinResult(meetingId, livekitUrl, token, me.getRole());
    }

    private boolean hasClosed(Meeting meeting) {
        if (meeting.isJoinClosed()) {
            return true; // 명시적 종료·취소
        }
        List<Session> sessions = sessionRepository.findByMeetingId(meeting.getId());
        int totalMinutes = sessions.stream().mapToInt(Session::getDurationMinutes).sum();
        if (totalMinutes == 0) {
            return false; // 세션 계획이 없으면 시간만으로 "끝났다" 볼 수 없다 — 명시적 종료로만 닫힌다.
        }
        Instant endAt = meeting.getStartAt().plus(Duration.ofMinutes(totalMinutes));
        return !Instant.now().isBefore(endAt);
    }

    private boolean isBeforeJoinWindow(Meeting meeting) {
        Instant opensAt = meeting.getStartAt().minus(Duration.ofMinutes(webPushProperties.reminderLeadMinutes()));
        return Instant.now().isBefore(opensAt);
    }

    private boolean isJoinClosedNow(Long meetingId) {
        return meetingRepository.findById(meetingId).map(Meeting::isJoinClosed).orElse(true);
    }

    private void ensureCapacity(String roomName, String identity) {
        List<LivekitModels.ParticipantInfo> current = listParticipantsOrCreate(roomName);
        boolean reconnect = current.stream().anyMatch(p -> p.getIdentity().equals(identity));
        if (!reconnect && current.size() >= MAX_PARTICIPANTS) {
            throw new MeetingFullException();
        }
    }

    private List<LivekitModels.ParticipantInfo> listParticipantsOrCreate(String roomName) {
        Response<List<LivekitModels.ParticipantInfo>> res =
                LiveKitCalls.execute(roomServiceClient.listParticipants(roomName));
        if (res.code() == 404) {
            return createRoomThenList(roomName);
        }
        return body(res);
    }

    private List<LivekitModels.ParticipantInfo> createRoomThenList(String roomName) {
        // 룸이 없다 = 최초 입장. maxParticipants 를 LiveKit 레벨에 걸어서
        // 체크-후-발급 사이 레이스가 나도 11번째 접속은 LiveKit 연결 단계에서 거부되게 한다.
        Response<LivekitModels.Room> createRes = LiveKitCalls.execute(
                roomServiceClient.createRoom(roomName, null, MAX_PARTICIPANTS, null, null, null, null, null, null));
        if (createRes.isSuccessful()) {
            return List.of(); // 내가 최초로 만든 룸 — 참가자 없음이 확실
        }
        // createRoom이 실패했다 = 동시 최초 입장으로 다른 요청이 이미 만들었을 수 있다.
        // 정확한 실패 코드를 짚지 않고, listParticipants 를 한 번 재조회해서 그 결과로 계속 진행한다.
        Response<List<LivekitModels.ParticipantInfo>> retry =
                LiveKitCalls.execute(roomServiceClient.listParticipants(roomName));
        return body(retry);
    }

    private List<LivekitModels.ParticipantInfo> body(Response<List<LivekitModels.ParticipantInfo>> res) {
        if (!res.isSuccessful() || res.body() == null) {
            throw new LiveKitCommunicationException("LiveKit 호출 실패: " + res.code());
        }
        return res.body();
    }

    private String issueAccessToken(String roomName, String identity, ParticipantRole role) {
        AccessToken token = new AccessToken(apiKey, apiSecret);
        token.setIdentity(identity);
        token.addGrants(new RoomJoin(true), new RoomName(roomName),
                new CanPublish(true), new CanSubscribe(true));
        token.getAttributes().put("role", role.name());
        return token.toJwt();
    }
}
