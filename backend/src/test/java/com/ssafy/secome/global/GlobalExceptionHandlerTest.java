package com.ssafy.secome.global;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.secome.meeting.application.LiveKitCommunicationException;
import com.ssafy.secome.meeting.application.MeetingFullException;
import com.ssafy.secome.meeting.application.MeetingNotFoundException;
import com.ssafy.secome.meeting.application.NotHostException;
import com.ssafy.secome.meeting.application.NotInvitedException;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.meeting.application.ParticipantNotFoundException;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    static Stream<Arguments> 예외와_응답() {
        return Stream.of(
                Arguments.of(new NotProjectMemberException(2L), HttpStatus.FORBIDDEN, "MEETING_004"),
                Arguments.of(new MeetingNotFoundException(), HttpStatus.NOT_FOUND, "MEETING_001"),
                Arguments.of(new NotInvitedException(), HttpStatus.FORBIDDEN, "MEETING_005"),
                Arguments.of(new MeetingFullException(), HttpStatus.CONFLICT, "MEETING_006"),
                Arguments.of(new NotHostException(), HttpStatus.FORBIDDEN, "AUTH_005"),
                Arguments.of(new ParticipantNotFoundException(), HttpStatus.NOT_FOUND, "MEETING_007"),
                Arguments.of(new LiveKitCommunicationException("연결 실패"),
                        HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_500"));
    }

    @ParameterizedTest(name = "{0} → {1} {2}")
    @MethodSource("예외와_응답")
    void 도메인_예외는_자기_ErrorCode_로_응답한다(
            BusinessException exception,
            HttpStatus expectedStatus,
            String expectedCode
    ) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/meetings");

        ResponseEntity<ErrorResponse> response = handler.handleBusiness(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(expectedStatus);
        Assertions.assertNotNull(response.getBody());
        assertThat(response.getBody().code()).isEqualTo(expectedCode);
        assertThat(response.getBody().path()).isEqualTo("/api/meetings");
    }
}
