package com.ssafy.secome.global;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ssafy.secome.ai.application.AiCallRateExceededException;
import com.ssafy.secome.meeting.application.LiveKitCommunicationException;
import com.ssafy.secome.meeting.application.MeetingFullException;
import com.ssafy.secome.meeting.application.MeetingNotFoundException;
import com.ssafy.secome.meeting.application.NotHostException;
import com.ssafy.secome.meeting.application.NotInvitedException;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.meeting.application.ParticipantNotFoundException;
import java.time.Duration;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.context.request.ServletWebRequest;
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
                Arguments.of(new AiCallRateExceededException(7L, Duration.ofSeconds(42)), HttpStatus.TOO_MANY_REQUESTS, "AI_004"),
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
    @DisplayName("Retry-After 는 언제 다시 오면 되는지 아는 예외에만 붙는다")
    class 재시도_시점 {

        @Test
        @DisplayName("초 단위 정수로 붙는다")
        void 붙는다() {
            ResponseEntity<ErrorResponse> response = handler.handleBusiness(
                    new AiCallRateExceededException(7L, Duration.ofSeconds(42)),
                    new MockHttpServletRequest("POST", "/api/meetings/1/minutes"));

            assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("42");
        }

        // 내림하면 클라이언트가 아직 풀리지 않은 시각에 다시 와서 429 를 한 번 더 받는다.
        @Test
        @DisplayName("소수점은 올린다")
        void 올림한다() {
            ResponseEntity<ErrorResponse> response = handler.handleBusiness(
                    new AiCallRateExceededException(7L, Duration.ofMillis(30_001)),
                    new MockHttpServletRequest("POST", "/api/meetings/1/minutes"));

            assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("31");
        }

        // 0 은 "지금 바로" 로 읽힌다.
        @Test
        @DisplayName("1 초 미만이어도 최소 1 초를 준다")
        void 최소_1초() {
            ResponseEntity<ErrorResponse> response = handler.handleBusiness(
                    new AiCallRateExceededException(7L, Duration.ZERO),
                    new MockHttpServletRequest("POST", "/api/meetings/1/minutes"));

            assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
        }

        @Test
        @DisplayName("모르는 예외에는 붙지 않는다 — 재시도해도 소용없는 403 에 대기 시간을 주면 안 된다")
        void 안_붙는다() {
            ResponseEntity<ErrorResponse> response = handler.handleBusiness(
                    new NotHostException(), new MockHttpServletRequest("DELETE", "/api/meetings/1"));

            assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNull();
        }
    }

    @Nested
    @DisplayName("Spring MVC 프로토콜 예외는 상태 코드로 매핑된다")
    class MVC_프로토콜_예외 {

        @Test
        @DisplayName("매핑된 상태 코드는 기존 ErrorCode 로 응답한다")
        void 매핑된_상태코드() {
            MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/meetings");
            ServletWebRequest webRequest = new ServletWebRequest(request);

            ResponseEntity<Object> response = handler.handleExceptionInternal(
                    new HttpRequestMethodNotSupportedException("PUT"),
                    null, new HttpHeaders(), HttpStatus.METHOD_NOT_ALLOWED, webRequest);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
            Assertions.assertInstanceOf(ErrorResponse.class, response.getBody());
            assertThat(((ErrorResponse) response.getBody()).code()).isEqualTo("COMMON_005");
        }

        @Test
        @DisplayName("매핑되지 않은 상태 코드(406 등)는 Spring 기본 처리로 위임한다")
        void 매핑되지_않은_상태코드는_위임한다() {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/meetings");
            ServletWebRequest webRequest = new ServletWebRequest(request);

            ResponseEntity<Object> response = handler.handleExceptionInternal(
                    new HttpMediaTypeNotAcceptableException("지원하지 않는 Accept"),
                    null, new HttpHeaders(), HttpStatus.NOT_ACCEPTABLE, webRequest);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_ACCEPTABLE);
            assertThat(response.getBody()).isNotInstanceOf(ErrorResponse.class);
        }
    }

    /**
     * 이 묶음이 없으면 안 된다. {@code BusinessException} 의 두 번째 인자는 "로그에 남길 맥락"
     * 이라고 선언돼 있었지만 핸들러가 그걸 받지 않아서, 40 개 예외가 조립한 문자열이 전부 버려지고
     * 있었다. 문서에만 있는 약속은 조용히 깨진다.
     */
    @Nested
    @DisplayName("4xx 로그에 예외가 들고 온 맥락을 붙인다")
    class 로그_맥락 {

        private final Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

        @BeforeEach
        void 로그를_받는다() {
            appender.start();
            logger.addAppender(appender);
        }

        @AfterEach
        void 로그를_놓는다() {
            logger.detachAppender(appender);
            appender.stop();
        }

        @Test
        @DisplayName("맥락이 있으면 한 줄에 붙는다 — 429 가 몇 번인지 말고 누구인지가 보여야 한다")
        void 맥락_있음() {
            handler.handleBusiness(new AiCallRateExceededException(7L, Duration.ofSeconds(42)),
                    new MockHttpServletRequest("POST", "/api/meetings/1/minutes"));

            assertThat(경고())
                    .contains("POST", "/api/meetings/1/minutes", "429", "AI_004")
                    .contains("회원 7");
        }

        @Test
        @DisplayName("1-인자 생성자를 쓴 예외는 ErrorCode 문구를 한 번 더 찍지 않는다")
        void 맥락_없음() {
            handler.handleBusiness(new NotHostException(),
                    new MockHttpServletRequest("DELETE", "/api/meetings/1"));

            assertThat(경고()).endsWith("AUTH_005");
        }

        // 프레임워크 메시지를 실으면 안 된다. MethodArgumentNotValidException.getMessage() 는
        // 거부된 값을 그대로 담아서, 길이 상한을 넘겨 거절된 요청 본문이 통째로 로그에 남는다.
        @Test
        @DisplayName("Spring MVC 프로토콜 예외는 프레임워크 메시지를 붙이지 않는다")
        void 프로토콜_예외() {
            MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/meetings");

            handler.handleExceptionInternal(
                    new HttpRequestMethodNotSupportedException("PUT"),
                    null, new HttpHeaders(), HttpStatus.METHOD_NOT_ALLOWED,
                    new ServletWebRequest(request));

            assertThat(경고()).endsWith("COMMON_005").doesNotContain(" — ");
        }

        @Test
        @DisplayName("5xx 는 여전히 warn 이 아니라 error 로만 남는다")
        void 서버_오류() {
            handler.handleBusiness(new LiveKitCommunicationException("연결 실패"),
                    new MockHttpServletRequest("POST", "/api/meetings"));

            assertThat(appender.list).noneMatch(event -> event.getLevel() == Level.WARN);
            assertThat(appender.list).anyMatch(event -> event.getLevel() == Level.ERROR);
        }

        private String 경고() {
            return appender.list.stream()
                    .filter(event -> event.getLevel() == Level.WARN)
                    .map(ILoggingEvent::getFormattedMessage)
                    .reduce((first, second) -> second)
                    .orElseThrow(() -> new AssertionError("WARN 로그가 없다"));
        }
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

        // RuntimeException fallback 이 잡으면 405 가 500 으로 나간다. 상속받은
        // ResponseEntityExceptionHandler.handleException 이 먼저 잡아야 한다.
        @Test
        @DisplayName("Spring MVC 프로토콜 예외는 상속받은 핸들러가 잡는다")
        void 프로토콜_예외는_상속받은_핸들러가_잡는다() {
            assertThat(resolver.resolveMethod(new HttpRequestMethodNotSupportedException("PUT")).getName())
                    .isEqualTo("handleException");
        }
    }
}
