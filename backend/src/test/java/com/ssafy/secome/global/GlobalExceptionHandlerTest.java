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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.method.annotation.ExceptionHandlerMethodResolver;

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

    @Test
    @DisplayName("변환되지 않은 런타임 예외는 500 COMMON_500 으로 나간다")
    void 상한을_넘은_예외() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/meetings");

        ResponseEntity<ErrorResponse> response =
                handler.handleUnexpected(new NullPointerException("버그"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        Assertions.assertNotNull(response.getBody());
        assertThat(response.getBody().code()).isEqualTo("COMMON_500");
    }

    @Nested
    @DisplayName("Spring 이 어느 핸들러를 고르는가")
    class 핸들러_선택 {

        private final ExceptionHandlerMethodResolver resolver =
                new ExceptionHandlerMethodResolver(GlobalExceptionHandler.class);

        @Test
        @DisplayName("BusinessException 은 fallback 이 아니라 handleBusiness 가 잡는다")
        void 도메인_예외() {
            assertThat(resolver.resolveMethod(new MeetingNotFoundException()).getName())
                    .isEqualTo("handleBusiness");
        }

        @Test
        @DisplayName("그 밖의 런타임 예외는 fallback 이 잡는다")
        void 미변환_예외() {
            assertThat(resolver.resolveMethod(new NullPointerException()).getName())
                    .isEqualTo("handleUnexpected");
        }

        // fallback 이 Exception 을 잡으면 405 가 500 으로 나간다. 여기 걸리지 않아야 한다.
        @Test
        @DisplayName("Spring MVC 프로토콜 예외는 우리 핸들러가 잡지 않는다")
        void 프로토콜_예외는_Spring_에_맡긴다() {
            assertThat(resolver.resolveMethod(new HttpRequestMethodNotSupportedException("PUT")))
                    .isNull();
        }
    }
}
