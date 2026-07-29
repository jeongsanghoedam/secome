package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.CancelMeetingService;
import com.ssafy.secome.meeting.application.CreateMeetingService;
import com.ssafy.secome.meeting.application.HostTransferResult;
import com.ssafy.secome.meeting.application.HostTransferService;
import com.ssafy.secome.meeting.application.MeetingCancelResult;
import com.ssafy.secome.meeting.application.MeetingDetailService;
import com.ssafy.secome.meeting.application.MeetingEndResult;
import com.ssafy.secome.meeting.application.MeetingEndService;
import com.ssafy.secome.meeting.application.MeetingJoinResult;
import com.ssafy.secome.meeting.application.MeetingJoinService;
import com.ssafy.secome.meeting.application.ConnectedMemberService;
import com.ssafy.secome.meeting.application.CreatedMeeting;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/meetings")
@RequiredArgsConstructor
public class MeetingController {

    private final CreateMeetingService createMeetingService;
    private final MeetingJoinService meetingJoinService;
    private final MeetingEndService meetingEndService;
    private final ConnectedMemberService connectedMemberService;
    private final HostTransferService hostTransferService;
    private final CancelMeetingService cancelMeetingService;
    private final MeetingDetailService meetingDetailService;

    @PostMapping
    public ResponseEntity<MeetingResponse> create(
            @AuthenticationPrincipal Long hostId,
            @Valid @RequestBody CreateMeetingRequest request
    ) {
        CreatedMeeting created = createMeetingService.create(request.toCommand(hostId));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(MeetingResponse.from(created));
    }

    @PostMapping("/{meetingId}/join")
    public ResponseEntity<MeetingJoinResponse> join(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long meetingId
    ) {
        MeetingJoinResult result = meetingJoinService.join(meetingId, memberId);
        return ResponseEntity.ok(MeetingJoinResponse.from(result));
    }

    @PostMapping("/{meetingId}/end")
    public ResponseEntity<MeetingEndResponse> end(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long meetingId
    ) {
        MeetingEndResult result = meetingEndService.end(meetingId, memberId);
        return ResponseEntity.ok(MeetingEndResponse.from(result));
    }

    @GetMapping("/{meetingId}")
    public ResponseEntity<MeetingDetailResponse> detail(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId
    ) {
        return ResponseEntity.ok(MeetingDetailResponse.from(meetingDetailService.getDetail(meetingId, requesterId)));
    }

    @GetMapping("/{meetingId}/connected-members")
    public ResponseEntity<ConnectedMembersResponse> connectedMembers(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long meetingId
    ) {
        return ResponseEntity.ok(ConnectedMembersResponse.from(connectedMemberService.list(meetingId, memberId)));
    }

    @PatchMapping("/{meetingId}/participants/{participantId}/role")
    public ResponseEntity<HostTransferResponse> changeRole(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long meetingId,
            @PathVariable Long participantId,
            @Valid @RequestBody RoleChangeRequest request
    ) {
        HostTransferResult result = hostTransferService.transfer(meetingId, memberId, participantId);
        return ResponseEntity.ok(HostTransferResponse.from(result));
    }

    @PostMapping("/{meetingId}/cancel")
    public ResponseEntity<MeetingCancelResponse> cancel(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long meetingId
    ) {
        MeetingCancelResult result = cancelMeetingService.cancel(meetingId, memberId);
        return ResponseEntity.ok(MeetingCancelResponse.from(result));
    }
}
