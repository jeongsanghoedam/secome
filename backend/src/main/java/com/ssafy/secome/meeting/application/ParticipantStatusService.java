package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import io.livekit.server.RoomServiceClient;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import livekit.LivekitModels;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import retrofit2.Response;

@Slf4j
@Service
@RequiredArgsConstructor
public class ParticipantStatusService {

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final ProjectMembershipReader projectMembershipReader;
    private final RoomServiceClient roomServiceClient;

    public List<ParticipantStatus> list(Long meetingId, Long memberId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(MeetingNotFoundException::new);

        if (!projectMembershipReader.isMember(meeting.getProjectId(), memberId)) {
            throw new NotProjectMemberException(memberId);
        }

        Map<Long, MeetingParticipant> invited = meetingParticipantRepository.findByMeetingId(meetingId).stream()
                .collect(Collectors.toMap(
                        MeetingParticipant::getMemberId, Function.identity(), this::selectLowerId));

        return listLiveParticipants(meetingId.toString()).stream()
                .map(p -> toStatus(p, invited))
                .filter(Objects::nonNull) // identity 파싱 실패 또는 초대 명단에 없는 경우(데이터 불일치) 방어적으로 제외
                .toList();
    }

    private ParticipantStatus toStatus(LivekitModels.ParticipantInfo p, Map<Long, MeetingParticipant> invited) {
        Long userId = parseUserId(p.getIdentity());
        if (userId == null) {
            return null;
        }
        MeetingParticipant participant = invited.get(userId);
        if (participant == null) {
            log.warn("LiveKit 참가자(identity={})가 초대 명단에 없어 결과에서 제외", p.getIdentity());
            return null;
        }
        ParticipantRole role = resolveRole(p, participant);
        boolean micEnabled = hasUnmutedTrack(p, LivekitModels.TrackSource.MICROPHONE);
        boolean camEnabled = hasUnmutedTrack(p, LivekitModels.TrackSource.CAMERA);
        Instant connectedAt = Instant.ofEpochMilli(p.getJoinedAtMs());
        return new ParticipantStatus(participant.getId(), userId, role, micEnabled, camEnabled, connectedAt);
    }

    private MeetingParticipant selectLowerId(MeetingParticipant a, MeetingParticipant b) {
        // DB 유니크 제약 없음 — findByMeetingId()는 정렬 순서를 보장하지 않으므로
        // 조회 순서에 좌우되지 않게 participantId(PK)가 더 작은 쪽으로 고정한다.
        MeetingParticipant selected = a.getId() <= b.getId() ? a : b;
        log.warn("회의 참가자 중복: meetingId={}, memberId={}, participantIds=[{}, {}], selectedId={}",
                a.getMeetingId(), a.getMemberId(), a.getId(), b.getId(), selected.getId());
        return selected;
    }

    private Long parseUserId(String identity) {
        try {
            return Long.valueOf(identity);
        } catch (NumberFormatException e) {
            log.warn("LiveKit identity({})가 숫자가 아니어서 결과에서 제외", identity);
            return null;
        }
    }

    private ParticipantRole resolveRole(LivekitModels.ParticipantInfo p, MeetingParticipant participant) {
        String raw = p.getAttributesMap().get("role");
        if (raw == null) {
            return participant.getRole(); // attributes가 비정상적으로 비어있을 때만 타는 방어적 폴백
        }
        try {
            return ParticipantRole.valueOf(raw);
        } catch (IllegalArgumentException e) {
            log.warn("LiveKit role attribute({})가 유효하지 않아 DB role로 폴백", raw);
            return participant.getRole();
        }
    }

    private boolean hasUnmutedTrack(LivekitModels.ParticipantInfo p, LivekitModels.TrackSource source) {
        // TrackType(AUDIO/VIDEO)만 보면 화면공유(SCREEN_SHARE/SCREEN_SHARE_AUDIO)도 같은 타입이라
        // 카메라/마이크로 오판한다 — source로 구분해야 한다.
        return p.getTracksList().stream().anyMatch(t -> t.getSource() == source && !t.getMuted());
    }

    private List<LivekitModels.ParticipantInfo> listLiveParticipants(String roomName) {
        Response<List<LivekitModels.ParticipantInfo>> res =
                LiveKitCalls.execute(roomServiceClient.listParticipants(roomName));
        if (res.code() == 404) {
            return List.of(); // 방이 없음 = 지금 아무도 없음 — /join과 달리 방을 새로 만들지 않는다
        }
        if (!res.isSuccessful() || res.body() == null) {
            throw new LiveKitCommunicationException("LiveKit 호출 실패: " + res.code());
        }
        return res.body();
    }
}
