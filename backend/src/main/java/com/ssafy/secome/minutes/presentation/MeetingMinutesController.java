package com.ssafy.secome.minutes.presentation;

import com.ssafy.secome.minutes.application.MeetingMinutesResult;
import com.ssafy.secome.minutes.application.MeetingMinutesService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/meetings/{meetingId}/minutes")
@RequiredArgsConstructor
public class MeetingMinutesController {

    private final MeetingMinutesService meetingMinutesService;

    @GetMapping
    public ResponseEntity<MeetingMinutesResult> get(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId
    ) {
        return ResponseEntity.ok(meetingMinutesService.getMinutes(meetingId, requesterId));
    }

    @PatchMapping
    public ResponseEntity<MeetingMinutesResult> update(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId,
            @Valid @RequestBody UpdateMeetingMinutesRequest request
    ) {
        return ResponseEntity.ok(meetingMinutesService.updateMinutes(request.toCommand(meetingId, requesterId)));
    }
}
