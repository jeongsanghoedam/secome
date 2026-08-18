package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.WebPushProperties;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingNotificationLog;
import com.ssafy.secome.meeting.domain.MeetingNotificationLogRepository;
import com.ssafy.secome.meeting.domain.MeetingNotificationType;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.notification.application.SendPushCommand;
import com.ssafy.secome.notification.application.SendPushService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * startAt 을 매분 폴링해 회의 알림을 보낸다. 트리거 하나로 예고(REMINDER)·시작(STARTED)을 모두 처리한다.
 * 중복 발송은 MeetingNotificationLog 로 막는다.
 */
@Component
@RequiredArgsConstructor
public class MeetingNotificationScheduler {

    // 앱이 잠깐 죽어 있었어도 놓친 '시작' 알림을 이 시간 안이면 따라잡는다. 그보다 오래 지난 회의는 무시.
    private static final Duration STARTED_GRACE = Duration.ofMinutes(10);

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository participantRepository;
    private final MeetingNotificationLogRepository logRepository;
    private final SendPushService sendPushService;
    private final WebPushProperties webPushProperties;

    @Scheduled(fixedDelayString = "60000") // fixedDelay: 실행이 겹치지 않는다.
    public void run() {
        int reminderLeadMinutes = webPushProperties.reminderLeadMinutes();
        Instant now = Instant.now();
        Instant from = now.minus(STARTED_GRACE);
        Instant to = now.plus(Duration.ofMinutes(reminderLeadMinutes));

        // TODO: notifyOnce 를 회의 단위로 격리할 것. 지금은 한 회의에서 예외가 나면 루프가 끝나
        //       뒤쪽 회의의 알림이 전부 누락된다. 게다가 발송 기록(logRepository.save)이 남지 않아
        //       1분 뒤 같은 회의에서 또 터진다 — 배치가 영구 정지한다.
        for (Meeting meeting : meetingRepository.findByStartAtBetween(from, to)) {
            if (!meeting.getStartAt().isAfter(now)) {
                notifyOnce(meeting, MeetingNotificationType.STARTED, "회의가 시작되었습니다");
            } else {
                notifyOnce(meeting, MeetingNotificationType.REMINDER,
                        "회의 시작 " + reminderLeadMinutes + "분 전");
            }
        }
    }

    private void notifyOnce(Meeting meeting, MeetingNotificationType type, String title) {
        if (logRepository.existsByMeetingIdAndType(meeting.getId(), type)) {
            return;
        }
        List<Long> memberIds = participantRepository.findByMeetingId(meeting.getId()).stream()
                .map(MeetingParticipant::getMemberId)
                .toList();
        if (memberIds.isEmpty()) {
            return;
        }
        // ponytail: 발송 후 로그 기록. 그 사이 크래시 시 드물게 재발송/누락 가능. (meeting,type) 유니크가 재발송을 막는다.
        sendPushService.send(new SendPushCommand(
                memberIds, title, meeting.getTitle(), "/meetings/" + meeting.getId()));
        logRepository.save(MeetingNotificationLog.of(meeting.getId(), type));
    }
}
