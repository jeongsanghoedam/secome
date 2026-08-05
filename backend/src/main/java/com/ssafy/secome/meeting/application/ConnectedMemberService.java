package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import io.livekit.server.RoomServiceClient;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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
public class ConnectedMemberService {

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final ProjectMembershipReader projectMembershipReader;
    private final RoomServiceClient roomServiceClient;
    private final MemberReader memberReader;

    public List<ConnectedMember> list(Long meetingId, Long memberId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(MeetingNotFoundException::new);

        if (!projectMembershipReader.isMember(meeting.getProjectId(), memberId)) {
            throw new NotProjectMemberException(memberId);
        }

        Map<Long, MeetingParticipant> invited = meetingParticipantRepository.findByMeetingId(meetingId).stream()
                .collect(Collectors.toMap(
                        MeetingParticipant::getMemberId, Function.identity(), this::selectLowerId));

        List<ConnectedMember> connectedMembers = listLiveParticipants(meetingId.toString()).stream()
                .filter(this::isMemberParticipant)
                .map(p -> toStatus(p, invited))
                .filter(Objects::nonNull) // identity 파싱 실패 또는 초대 명단에 없는 경우(데이터 불일치) 방어적으로 제외
                .toList();

        Set<Long> connectedMemberIds = connectedMembers.stream().map(ConnectedMember::memberId).collect(Collectors.toSet());
        Map<Long, MemberProfile> profiles = memberReader.profilesOf(connectedMemberIds);

        return connectedMembers.stream()
                .map(cm -> withProfile(cm, profiles.get(cm.memberId())))
                .toList();
    }

    private boolean isMemberParticipant(LivekitModels.ParticipantInfo p) {
        // 녹화(EGRESS) 등 LiveKit이 직접 붙인 참가자는 identity가 회원 ID가 아니다.
        // 정상 상황이므로 경고 없이 뺀다 — 여기서 안 거르면 폴링마다 파싱 실패 WARN이 쌓인다.
        return p.getKind() == LivekitModels.ParticipantInfo.Kind.STANDARD;
    }

    private ConnectedMember toStatus(LivekitModels.ParticipantInfo p, Map<Long, MeetingParticipant> invited) {
        Long memberId = parseMemberId(p.getIdentity());
        if (memberId == null) {
            return null;
        }
        MeetingParticipant participant = invited.get(memberId);
        if (participant == null) {
            log.warn("LiveKit 참가자(identity={})가 초대 명단에 없어 결과에서 제외", p.getIdentity());
            return null;
        }
        boolean micEnabled = hasUnmutedTrack(p, LivekitModels.TrackSource.MICROPHONE);
        boolean camEnabled = hasUnmutedTrack(p, LivekitModels.TrackSource.CAMERA);
        Instant connectedAt = Instant.ofEpochMilli(p.getJoinedAtMs());
        return new ConnectedMember(
                participant.getId(), memberId, participant.getRole(), micEnabled, camEnabled, connectedAt,
                null, null, null);
    }

    private ConnectedMember withProfile(ConnectedMember cm, MemberProfile profile) {
        // 탈퇴 등으로 프로필을 못 찾으면 null로 채운다 — 예외를 던지지 않는다(§6-4/§6-9와 동일한 방어 원칙)
        return new ConnectedMember(
                cm.participantId(), cm.memberId(), cm.role(), cm.micEnabled(), cm.camEnabled(), cm.connectedAt(),
                profile != null ? profile.name() : null,
                profile != null ? profile.email() : null,
                profile != null ? profile.profileImageUrl() : null);
    }

    private MeetingParticipant selectLowerId(MeetingParticipant a, MeetingParticipant b) {
        // DB 유니크 제약 없음 — findByMeetingId()는 정렬 순서를 보장하지 않으므로
        // 조회 순서에 좌우되지 않게 participantId(PK)가 더 작은 쪽으로 고정한다.
        MeetingParticipant selected = a.getId() <= b.getId() ? a : b;
        log.warn("회의 참가자 중복: meetingId={}, memberId={}, participantIds=[{}, {}], selectedId={}",
                a.getMeetingId(), a.getMemberId(), a.getId(), b.getId(), selected.getId());
        return selected;
    }

    private Long parseMemberId(String identity) {
        try {
            return Long.valueOf(identity);
        } catch (NumberFormatException e) {
            log.warn("LiveKit identity({})가 숫자가 아니어서 결과에서 제외", identity);
            return null;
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
