package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.SessionEndService;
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
    public ResponseEntity<SessionPlanResponse> replace(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId,
            @Valid @RequestBody SetSessionsRequest request
    ) {
        return ResponseEntity.ok(SessionPlanResponse.from(
                sessionService.replace(request.toCommand(meetingId, requesterId))));
    }

    @GetMapping
    public ResponseEntity<SessionPlanResponse> get(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId
    ) {
        return ResponseEntity.ok(SessionPlanResponse.from(sessionService.getSessions(meetingId, requesterId)));
    }

    @GetMapping("/progress")
    public ResponseEntity<SessionProgressResponse> progress(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId
    ) {
        return ResponseEntity.ok(SessionProgressResponse.from(sessionService.getProgress(meetingId, requesterId)));
    }

    @PostMapping("/{sessionId}/start")
    public ResponseEntity<SessionResponse> start(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId,
            @PathVariable Long sessionId
    ) {
        return ResponseEntity.ok(SessionResponse.from(
                sessionStartService.start(meetingId, sessionId, requesterId)));
    }

    @PostMapping("/{sessionId}/end")
    public ResponseEntity<SessionResponse> end(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId,
            @PathVariable Long sessionId
    ) {
        return ResponseEntity.ok(SessionResponse.from(
                sessionEndService.end(meetingId, sessionId, requesterId)));
    }
}
