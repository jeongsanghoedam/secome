package com.ssafy.secome.global;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.secome.meeting.application.LiveKitCommunicationException;
import com.ssafy.secome.meeting.application.MeetingFullException;
import com.ssafy.secome.meeting.application.MeetingNotFoundException;
import com.ssafy.secome.meeting.application.NotHostException;
import com.ssafy.secome.meeting.application.NotInvitedException;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.meeting.application.ParticipantNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/meetings");
        return request;
    }

    @Test
    @DisplayName("NotProjectMemberException 은 403 MEETING_004 로 매핑된다")
    void notProjectMember_매핑() {
        ResponseEntity<ErrorResponse> response =
                handler.handleNotProjectMember(new NotProjectMemberException(2L), request());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        Assertions.assertNotNull(response.getBody());
        assertThat(response.getBody().code()).isEqualTo("MEETING_004");
    }

    @Test
    @DisplayName("MeetingNotFoundException 은 404 MEETING_001 로 매핑된다")
    void meetingNotFound_매핑() {
        ResponseEntity<ErrorResponse> response =
                handler.handleMeetingNotFound(new MeetingNotFoundException(), request());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        Assertions.assertNotNull(response.getBody());
        assertThat(response.getBody().code()).isEqualTo("MEETING_001");
    }

    @Test
    @DisplayName("NotInvitedException 은 403 MEETING_005 로 매핑된다")
    void notInvited_매핑() {
        ResponseEntity<ErrorResponse> response =
                handler.handleNotInvited(new NotInvitedException(), request());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        Assertions.assertNotNull(response.getBody());
        assertThat(response.getBody().code()).isEqualTo("MEETING_005");
    }

    @Test
    @DisplayName("MeetingFullException 은 409 MEETING_006 으로 매핑된다")
    void meetingFull_매핑() {
        ResponseEntity<ErrorResponse> response =
                handler.handleMeetingFull(new MeetingFullException(), request());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        Assertions.assertNotNull(response.getBody());
        assertThat(response.getBody().code()).isEqualTo("MEETING_006");
    }

    @Test
    @DisplayName("NotHostException 은 403 AUTH_005 로 매핑된다")
    void notHost_매핑() {
        ResponseEntity<ErrorResponse> response =
                handler.handleNotHost(new NotHostException(), request());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        Assertions.assertNotNull(response.getBody());
        assertThat(response.getBody().code()).isEqualTo("AUTH_005");
    }

    @Test
    @DisplayName("ParticipantNotFoundException 은 404 MEETING_007 로 매핑된다")
    void participantNotFound_매핑() {
        ResponseEntity<ErrorResponse> response =
                handler.handleParticipantNotFound(new ParticipantNotFoundException(), request());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        Assertions.assertNotNull(response.getBody());
        assertThat(response.getBody().code()).isEqualTo("MEETING_007");
    }

    @Test
    @DisplayName("LiveKitCommunicationException 은 500 COMMON_500 으로 매핑된다")
    void liveKitCommunication_매핑() {
        ResponseEntity<ErrorResponse> response =
                handler.handleLiveKitCommunication(new LiveKitCommunicationException("연결 실패"), request());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        Assertions.assertNotNull(response.getBody());
        assertThat(response.getBody().code()).isEqualTo("COMMON_500");
    }
}
