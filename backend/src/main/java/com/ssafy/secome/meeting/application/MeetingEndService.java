package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import io.livekit.server.RoomServiceClient;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import retrofit2.Response;

@Slf4j
@Service
@RequiredArgsConstructor
public class MeetingEndService {

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final RoomServiceClient roomServiceClient;
    private final SessionEndService sessionEndService;

    public MeetingEndResult end(Long meetingId, Long memberId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(MeetingNotFoundException::new);

        if (meeting.isEnded()) {
            throw new MeetingNotFoundException();
        }

        MeetingParticipant caller = meetingParticipantRepository.findByMeetingId(meetingId).stream()
                .filter(p -> p.getMemberId().equals(memberId))
                .findFirst()
                .orElseThrow(NotHostException::new);
        if (caller.getRole() != ParticipantRole.HOST) {
            throw new NotHostException();
        }

        if (!meeting.isEnding()) {
            meeting.beginEnding(Instant.now());
            try {
                meeting = meetingRepository.save(meeting);
            } catch (ObjectOptimisticLockingFailureException e) {
                throw new MeetingNotFoundException();
            }
        }

        // if 블록 밖이라, 선점만 된 채 남은 회의에 /end 가 다시 불려도(ADR 0005) 세션이 정리된다.
        sessionEndService.endInProgress(meetingId, Instant.now());

        // 룸 삭제는 뒷정리다 — 실패해도 종료 기록을 막지 않는다. 여기서 예외를 올리면 endStartedAt 만
        // 채워진 회의가 남아 입장·수정·취소가 모두 막힌다. 남은 룸은 LiveKit emptyTimeout 이 회수한다.
        try {
            deleteRoom(meetingId.toString());
        } catch (LiveKitCommunicationException e) {
            log.warn("회의 종료 중 LiveKit 룸 삭제 실패 — emptyTimeout 회수에 맡기고 종료를 진행한다: meetingId={}",
                    meetingId, e);
        }

        Instant completedAt = Instant.now();
        meeting.end(completedAt);
        try {
            meeting = meetingRepository.save(meeting);
        } catch (ObjectOptimisticLockingFailureException e) {
            Meeting confirmed = meetingRepository.findById(meetingId).orElseThrow(MeetingNotFoundException::new);
            if (!confirmed.isEnded()) {
                throw e;
            }
            return new MeetingEndResult(meetingId, confirmed.getEndedAt());
        }

        return new MeetingEndResult(meetingId, completedAt);
    }

    private void deleteRoom(String roomName) {
        Response<Void> res = LiveKitCalls.execute(roomServiceClient.deleteRoom(roomName));
        if (res.isSuccessful() || res.code() == 404) {
            return;
        }
        throw new LiveKitCommunicationException("LiveKit 호출 실패: " + res.code());
    }
}
