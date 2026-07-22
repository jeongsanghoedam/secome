package com.ssafy.secome.global;

import com.ssafy.secome.meeting.application.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            MethodArgumentNotValidException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.COMMON_001, request);
    }

    @ExceptionHandler(NotProjectMemberException.class)
    public ResponseEntity<ErrorResponse> handleNotProjectMember(
            NotProjectMemberException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_004, request);
    }

    @ExceptionHandler(MeetingNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleMeetingNotFound(
            MeetingNotFoundException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_001, request);
    }

    @ExceptionHandler(NotHostException.class)
    public ResponseEntity<ErrorResponse> handleNotHost(
            NotHostException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.AUTH_005, request);
    }

    @ExceptionHandler(NotInvitedException.class)
    public ResponseEntity<ErrorResponse> handleNotInvited(
            NotInvitedException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_005, request);
    }

    @ExceptionHandler(MeetingFullException.class)
    public ResponseEntity<ErrorResponse> handleMeetingFull(
            MeetingFullException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_006, request);
    }

    @ExceptionHandler(LiveKitCommunicationException.class)
    public ResponseEntity<ErrorResponse> handleLiveKitCommunication(
            LiveKitCommunicationException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.COMMON_500, request);
    }

    @ExceptionHandler(NotMeetingParticipantException.class)
    public ResponseEntity<ErrorResponse> handleNotMeetingParticipant(
            NotMeetingParticipantException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_005, request);
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(
            NotFoundException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.COMMON_004, request);
    }

    private ResponseEntity<ErrorResponse> build(
            ErrorCode errorCode,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, request.getRequestURI()));
    }
}
