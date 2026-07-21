package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import java.util.List;

public record CreatedMeeting(Meeting meeting, List<MeetingParticipant> participants) {
}
