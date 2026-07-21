package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.SessionService;
import com.ssafy.secome.meeting.application.SessionView;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/meetings/{meetingId}/sessions")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;

    @PutMapping
    public List<SessionView> replace(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId,
            @Valid @RequestBody SetSessionsRequest request
    ) {
        return sessionService.replace(request.toCommand(meetingId, requesterId));
    }

    @GetMapping
    public List<SessionView> get(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId
    ) {
        return sessionService.getSessions(meetingId, requesterId);
    }
}
