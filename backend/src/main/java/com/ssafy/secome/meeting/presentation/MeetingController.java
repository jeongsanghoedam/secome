package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.CreateMeetingService;
import com.ssafy.secome.meeting.application.CreatedMeeting;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/meetings")
@RequiredArgsConstructor
public class MeetingController {

    private final CreateMeetingService createMeetingService;

    @PostMapping
    public ResponseEntity<MeetingResponse> create(
            @AuthenticationPrincipal Long hostId,
            @Valid @RequestBody CreateMeetingRequest request
    ) {
        CreatedMeeting created = createMeetingService.create(request.toCommand(hostId));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(MeetingResponse.from(created.meeting(), created.participants()));
    }
}
