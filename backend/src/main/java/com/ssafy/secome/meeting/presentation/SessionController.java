package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.SessionEndService;
import com.ssafy.secome.meeting.application.SessionPlanResult;
import com.ssafy.secome.meeting.application.SessionProgressResult;
import com.ssafy.secome.meeting.application.SessionResult;
import com.ssafy.secome.meeting.application.SessionService;
import com.ssafy.secome.meeting.application.SessionStartService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/meetings/{meetingId}/sessions")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;
    private final SessionStartService sessionStartService;
    private final SessionEndService sessionEndService;

    @PutMapping
    public ResponseEntity<SessionPlanResult> replace(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId,
            @Valid @RequestBody SetSessionsRequest request
    ) {
        return ResponseEntity.ok(sessionService.replace(request.toCommand(meetingId, requesterId)));
    }

    @GetMapping
    public ResponseEntity<SessionPlanResult> get(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId
    ) {
        return ResponseEntity.ok(sessionService.getSessions(meetingId, requesterId));
    }

    @GetMapping("/progress")
    public ResponseEntity<SessionProgressResult> progress(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId
    ) {
        return ResponseEntity.ok(sessionService.getProgress(meetingId, requesterId));
    }

    @PostMapping("/{sessionId}/start")
    public ResponseEntity<SessionResult> start(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId,
            @PathVariable Long sessionId
    ) {
        return ResponseEntity.ok(sessionStartService.start(meetingId, sessionId, requesterId));
    }

    @PostMapping("/{sessionId}/end")
    public ResponseEntity<SessionResult> end(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId,
            @PathVariable Long sessionId
    ) {
        return ResponseEntity.ok(sessionEndService.end(meetingId, sessionId, requesterId));
    }
}
