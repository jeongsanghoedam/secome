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
import java.util.stream.Collectors;
import livekit.LivekitModels;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import retrofit2.Response;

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
                .collect(Collectors.toMap(MeetingParticipant::getMemberId, p -> p));

        return listLiveParticipants(meetingId.toString()).stream()
                .map(p -> toStatus(p, invited))
                .filter(Objects::nonNull) // 초대 명단에 없는데 LiveKit에 붙어있는 경우(데이터 불일치) 방어적으로 제외
                .toList();
    }

    private ParticipantStatus toStatus(LivekitModels.ParticipantInfo p, Map<Long, MeetingParticipant> invited) {
        Long userId = Long.valueOf(p.getIdentity());
        MeetingParticipant participant = invited.get(userId);
        if (participant == null) {
            return null;
        }
        ParticipantRole role = resolveRole(p, participant);
        boolean micEnabled = hasUnmutedTrack(p, LivekitModels.TrackType.AUDIO);
        boolean camEnabled = hasUnmutedTrack(p, LivekitModels.TrackType.VIDEO);
        Instant connectedAt = Instant.ofEpochMilli(p.getJoinedAtMs());
        return new ParticipantStatus(participant.getId(), userId, role, micEnabled, camEnabled, connectedAt);
    }

    private ParticipantRole resolveRole(LivekitModels.ParticipantInfo p, MeetingParticipant participant) {
        String raw = p.getAttributesMap().get("role");
        if (raw == null) {
            return participant.getRole(); // attributes가 비정상적으로 비어있을 때만 타는 방어적 폴백
        }
        return ParticipantRole.valueOf(raw);
    }

    private boolean hasUnmutedTrack(LivekitModels.ParticipantInfo p, LivekitModels.TrackType type) {
        return p.getTracksList().stream().anyMatch(t -> t.getType() == type && !t.getMuted());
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
