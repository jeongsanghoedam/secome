package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.MeetingService;
import com.ssafy.secome.meeting.application.MeetingSummary;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/teams/{teamId}/meetings")
@RequiredArgsConstructor
public class TeamMeetingController {

    private final MeetingService meetingService;

    @GetMapping
    public ResponseEntity<List<MeetingSummary>> list(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long teamId
    ) {
        return ResponseEntity.ok(meetingService.list(teamId, requesterId));
    }
}
