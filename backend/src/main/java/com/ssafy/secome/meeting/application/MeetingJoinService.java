package com.ssafy.secome.meeting.application;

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
    private final MeetingProperties meetingProperties;

    @Value("${livekit.url}")
    private String livekitUrl;
    @Value("${livekit.api-key}")
    private String apiKey;
    @Value("${livekit.api-secret}")
    private String apiSecret;

    public MeetingJoinResult join(Long meetingId, Long memberId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(MeetingNotFoundException::new);
        Instant now = Instant.now();
        if (meeting.isNoLongerJoinable(now, plannedDuration(meeting))) {
            throw new MeetingNotFoundException();
        }
        MeetingParticipant me = meetingParticipantRepository.findByMeetingId(meetingId).stream()
                .filter(participant -> participant.getMemberId().equals(memberId))
                .findFirst()
                .orElseThrow(NotInvitedException::new);
        if (meeting.isNotYetJoinable(now, earlyJoinAllowance())) {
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

    // 세션 계획의 총 소요시간. 판단은 Meeting 이 하고, 서비스는 세션 데이터만 모아 넘긴다.
    private Duration plannedDuration(Meeting meeting) {
        int totalMinutes = sessionRepository.findByMeetingId(meeting.getId()).stream()
                .mapToInt(Session::getDurationMinutes).sum();
        return Duration.ofMinutes(totalMinutes);
    }

    private Duration earlyJoinAllowance() {
        return Duration.ofMinutes(meetingProperties.earlyJoinMinutes());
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
