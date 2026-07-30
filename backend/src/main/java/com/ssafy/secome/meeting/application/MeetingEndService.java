package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import io.livekit.server.RoomServiceClient;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import retrofit2.Response;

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

        // 선점 이후에, 그리고 if 블록 밖에서 부른다 — deleteRoom 이 실패해 /end 가 재호출돼도 다시 정리된다.
        sessionEndService.endInProgress(meetingId, Instant.now());

        deleteRoom(meetingId.toString());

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
