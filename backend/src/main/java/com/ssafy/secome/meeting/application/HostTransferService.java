package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import io.livekit.server.RoomServiceClient;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import livekit.LivekitModels;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import retrofit2.Response;

@Slf4j
@Service
@RequiredArgsConstructor
public class HostTransferService {

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final RoomServiceClient roomServiceClient;

    public HostTransferResult transfer(Long meetingId, Long callerId, Long targetParticipantId) {
        Meeting meeting = meetingRepository.findById(meetingId).orElseThrow(MeetingNotFoundException::new);
        if (meeting.isJoinClosed()) {
            throw new MeetingNotFoundException();
        }

        List<MeetingParticipant> invited = meetingParticipantRepository.findByMeetingId(meetingId);

        MeetingParticipant caller = resolveCaller(invited, callerId);
        MeetingParticipant target = resolveTarget(invited, targetParticipantId);

        if (target.getId().equals(caller.getId()) && caller.getRole() == ParticipantRole.HOST) {
            return new HostTransferResult(target.getId(), ParticipantRole.HOST); // 이미 호스트 — 멱등
        }

        // 호스트가 아닌 호출자는 본인을 대상으로 하는 셀프 클레임만 시도할 수 있다.
        // (대리 지정은 LiveKit 확인 없이 즉시 거부)
        boolean selfClaim = caller.getRole() != ParticipantRole.HOST;
        if (selfClaim && !target.getId().equals(caller.getId())) {
            throw new NotHostException();
        }

        String roomName = meetingId.toString();
        Set<String> liveIdentities = listLiveIdentities(roomName); // 통신 실패 시 500 — 아직 DB 안 건드림, 안전

        MeetingParticipant currentHost = determineCurrentHost(invited, caller);

        if (selfClaim) {
            if (liveIdentities.contains(currentHost.getMemberId().toString())) {
                throw new NotHostException(); // 호스트가 아직 LiveKit에 살아있음 — 셀프 클레임 불가
            }
        } else {
            String targetIdentity = target.getMemberId().toString();
            if (!liveIdentities.contains(targetIdentity)) {
                throw new ParticipantNotFoundException(); // 대상이 지금 접속 중이 아님
            }
        }

        if (isJoinClosedNow(meetingId)) {
            throw new MeetingNotFoundException(); // saveAll 직전 재확인 — 그 사이 /end가 진행됨
        }

        currentHost.demoteToParticipant();
        target.promoteToHost();
        try {
            meetingParticipantRepository.saveAll(List.of(currentHost, target)); // 원자적 갱신
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new NotHostException(); // 동시 위임/셀프클레임 충돌 — 그 사이 다른 요청이 currentHost를 강등시킴
        }

        // 이 시점부터 DB는 이미 확정 — 아래는 전부 best-effort, 실패해도 API는 성공으로 응답
        updateLiveAttributesBestEffort(roomName, target.getMemberId().toString(), ParticipantRole.HOST);
        String currentHostIdentity = currentHost.getMemberId().toString();
        if (liveIdentities.contains(currentHostIdentity)) {
            updateLiveAttributesBestEffort(roomName, currentHostIdentity, ParticipantRole.PARTICIPANT);
        }

        return new HostTransferResult(target.getId(), ParticipantRole.HOST);
    }

    private MeetingParticipant resolveCaller(List<MeetingParticipant> invited, Long callerId) {
        return invited.stream()
                .filter(p -> p.getMemberId().equals(callerId))
                .findFirst()
                .orElseThrow(NotHostException::new);
    }

    private MeetingParticipant resolveTarget(List<MeetingParticipant> invited, Long targetParticipantId) {
        return invited.stream()
                .filter(p -> p.getId().equals(targetParticipantId))
                .findFirst()
                .orElseThrow(ParticipantNotFoundException::new);
    }

    private MeetingParticipant determineCurrentHost(List<MeetingParticipant> invited, MeetingParticipant caller) {
        return caller.getRole() == ParticipantRole.HOST
                ? caller
                : invited.stream()
                        .filter(p -> p.getRole() == ParticipantRole.HOST)
                        .findFirst()
                        .orElseThrow(() -> new IllegalStateException("호스트가 없는 회의"));
    }

    private boolean isJoinClosedNow(Long meetingId) {
        return meetingRepository.findById(meetingId).map(Meeting::isJoinClosed).orElse(true);
    }

    private Set<String> listLiveIdentities(String roomName) {
        Response<List<LivekitModels.ParticipantInfo>> res =
                LiveKitCalls.execute(roomServiceClient.listParticipants(roomName));
        if (res.code() == 404) {
            return Set.of(); // 방 자체가 없음 = 아무도 없음
        }
        if (!res.isSuccessful() || res.body() == null) {
            throw new LiveKitCommunicationException("LiveKit 호출 실패: " + res.code());
        }
        return res.body().stream().map(LivekitModels.ParticipantInfo::getIdentity).collect(Collectors.toSet());
    }

    private void updateLiveAttributesBestEffort(String roomName, String identity, ParticipantRole role) {
        try {
            Response<LivekitModels.ParticipantInfo> res = LiveKitCalls.execute(
                    roomServiceClient.updateParticipant(roomName, identity, null, null, null,
                            Map.of("role", role.name())));
            if (!res.isSuccessful()) {
                log.warn("LiveKit attributes 갱신 실패(best-effort, DB는 이미 확정): identity={}, role={}, code={}",
                        identity, role, res.code());
            }
        } catch (LiveKitCommunicationException e) {
            log.warn("LiveKit attributes 갱신 중 통신 실패(best-effort, DB는 이미 확정): identity={}, role={}",
                    identity, role, e);
        }
    }
}
