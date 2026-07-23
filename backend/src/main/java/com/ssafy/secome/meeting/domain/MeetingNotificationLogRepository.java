package com.ssafy.secome.meeting.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MeetingNotificationLogRepository extends JpaRepository<MeetingNotificationLog, Long> {

    boolean existsByMeetingIdAndType(Long meetingId, MeetingNotificationType type);
}
