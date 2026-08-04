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
@RequestMapping("/projects/{projectId}/meetings")
@RequiredArgsConstructor
public class ProjectMeetingController {

    private final MeetingService meetingService;

    @GetMapping
    public ResponseEntity<List<MeetingSummary>> list(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long projectId
    ) {
        return ResponseEntity.ok(meetingService.list(projectId, requesterId));
    }

    /** 회의록 아카이브용 — 위 목록이 종료 회의를 걸러내므로 별도 경로로 내려준다. */
    @GetMapping("/ended")
    public ResponseEntity<List<MeetingSummary>> listEnded(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long projectId
    ) {
        return ResponseEntity.ok(meetingService.listEnded(projectId, requesterId));
    }
}
