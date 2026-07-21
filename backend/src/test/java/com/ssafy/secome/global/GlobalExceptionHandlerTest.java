package com.ssafy.secome.global;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.secome.meeting.application.NotTeamMemberException;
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
    @DisplayName("NotTeamMemberException 은 403 MEETING_004 로 매핑된다")
    void notTeamMember_매핑() {
        ResponseEntity<ErrorResponse> response =
                handler.handleNotTeamMember(new NotTeamMemberException(2L), request());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        Assertions.assertNotNull(response.getBody());
        assertThat(response.getBody().code()).isEqualTo("MEETING_004");
    }
}
