# 0010. 예외 전략: 경계에서 변환하고, 레이어마다 상한을 둔다

- 날짜: 2026-07-27
- 상태: Proposed

## 맥락 (Context)

[0004](0004-common-error-response.md) 에서 공통 응답 형식(`ErrorResponse`)과 `ErrorCode` enum 을
정했다. 도메인이 늘면서 그것을 실어 나르는 방식에 세 가지 압력이 쌓였다.

**1. `GlobalExceptionHandler` 가 240줄짜리 수동 매핑 테이블이 됐다.**

```java
@ExceptionHandler(MeetingNotFoundException.class)
public ResponseEntity<ErrorResponse> handleMeetingNotFound(...) {
    return build(ErrorCode.MEETING_001, request);   // 이 6줄이 20번 반복
}
```

도메인 예외를 하나 추가하려면 항상 두 파일을 고쳐야 한다. `meeting` 과 `document` 에 같은 이름의
`NotProjectMemberException` 이 생겼을 때는 와일드카드 import 가 핸들러를 조용히 다른 타입으로
바꿔서, 방어 주석을 코드에 박아야 했다.

**2. `global` 과 도메인이 순환한다.** ([0001](0001-domain-first-package-structure.md) 규칙 3 위반)

| 도메인 | `global` → 도메인 | 도메인 → `global` |
| --- | --- | --- |
| `meeting` | 핸들러가 예외 8개 import | `SessionService` → `NotFoundException` |
| `document` | 핸들러가 예외 3개 import | `DocumentService` → `NotFoundException` |
| `project` | 핸들러가 예외 5개 import | `ProjectQueryService` 외 → `NotFoundException` |

지금 규모에선 안 아프지만, 도메인을 폴더째 떼어내려는 시점에 정확히 여기서 막힌다.

**3. 외부 라이브러리 예외가 어디까지 올라가도 되는지 정해진 적이 없다.**

`LiveKitCalls` 는 `IOException` 을 경계에서 `LiveKitCommunicationException` 으로 바꿔 막고 있고,
`WebPushSender` 는 발송 실패를 `PushSendResult.FAILED` 값으로 바꾼다. 반면 `SendPushService` 는
Jackson 예외를 JDK `IllegalStateException` 으로 바꾸고, `JwtAuthenticationFilter` 는
`catch (Exception)` 으로 전부 삼켜 401 을 보낸다. 같은 문제에 네 가지 답이 있다.

**4. `RuntimeException` fallback 이 Spring MVC 자체 프로토콜 예외까지 삼킨다.**

`MethodArgumentTypeMismatchException`(경로/쿼리 파라미터 타입 불일치), `HttpRequestMethodNotSupportedException`(405),
`NoResourceFoundException`(404 라우팅 실패) 은 컨트롤러 코드가 실행되기도 전에 Spring MVC 가 던지는
예외라 `BusinessException` 이 아니다. 지금은 전부 `RuntimeException` fallback 에 걸려 원래
400/404/405 여야 할 응답이 500 으로 나간다. `docs/todo.md` 3번 항목(`COMMON_005` 미사용)이 이
증상이다.

## 결정 (Decision)

**모든 내부 예외는 `ErrorCode` 를 스스로 들고 다닌다(`BusinessException`). 외부 예외는 그 라이브러리를
import 한 파일을 넘지 못하고, JDK 예외는 자기 패키지를 넘지 못한다. `presentation` 을 통과할 수 있는
것은 `BusinessException` 뿐이며, 그 외가 도달하면 버그로 간주해 `ERROR` 로그와 함께 500 을 낸다.**

### 예외의 형태

```java
// global/BusinessException.java
public abstract class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    protected BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage());
    }

    // 로그에 남길 맥락(어떤 ID였는지)이 있을 때. 응답 메시지는 항상 ErrorCode 쪽을 쓴다.
    protected BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
```

도메인 예외는 이름을 유지한 채 자기 코드를 선언한다.

```java
public class MeetingNotFoundException extends BusinessException {
    public MeetingNotFoundException() { super(ErrorCode.MEETING_001); }
}
```

핸들러의 도메인 매핑 20개는 하나로 줄어든다.

```java
@ExceptionHandler(BusinessException.class)
public ResponseEntity<ErrorResponse> handleBusiness(BusinessException e, HttpServletRequest request) {
    return build(e.getErrorCode(), request);
}
```

### 상한 규칙

| 레이어 | 여기서 던지는 것 | **여기가 상한인 것** |
| --- | --- | --- |
| `infrastructure` | 변환된 내부 예외 | 외부 라이브러리 예외. **그 라이브러리를 import 한 파일** 밖으로 못 나간다 |
| `domain` | 도메인 예외 | JDK 예외(`IllegalArgumentException` 등). domain 패키지 안에서 끝난다 |
| `application` | 도메인 예외 + 자기 예외 | 외부 예외는 여기 도달하지 않는다 |
| `presentation` | 던지지 않는다 | — |
| `global` 핸들러 | — | `BusinessException`. HTTP 를 아는 유일한 곳 |

### Spring MVC 프로토콜 예외

위 상한 규칙은 애플리케이션 코드가 던지는 예외를 다룬다. `MethodArgumentTypeMismatchException` 같은
MVC 프로토콜 예외는 컨트롤러가 호출되기 전 단계에서 Spring 이 직접 던지므로 이 규칙의 대상이 아니다
— `BusinessException` 을 강제할 수 없는 별도 카테고리다. `GlobalExceptionHandler` 가
`ResponseEntityExceptionHandler` 를 상속해 이 카테고리를 다룬다.

```java
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request
    ) {
        ErrorCode resolved = resolve(status);
        if (resolved == null) {
            return super.handleExceptionInternal(e, body, headers, status, request);
        }
        HttpServletRequest httpRequest = ((ServletWebRequest) request).getRequest();
        ResponseEntity<ErrorResponse> built = build(resolved, httpRequest);
        return new ResponseEntity<>(built.getBody(), built.getStatusCode());
    }

    private ErrorCode resolve(HttpStatusCode status) {
        if (status.value() == 400) return ErrorCode.COMMON_001;
        if (status.value() == 401) return ErrorCode.COMMON_002;
        if (status.value() == 403) return ErrorCode.COMMON_003;
        if (status.value() == 404) return ErrorCode.COMMON_004;
        if (status.value() == 405) return ErrorCode.COMMON_005;
        if (status.value() == 500) return ErrorCode.COMMON_500;
        return null;
    }
}
```

기존에 직접 선언한 `@ExceptionHandler(BusinessException.class)` / `MethodArgumentNotValidException`
/ `HttpMessageNotReadableException` / `RuntimeException` 은 그대로 둔다 — 서브클래스에 직접 선언된
핸들러가 상속받은 핸들러보다 항상 먼저 매칭되므로 기존 동작은 바뀌지 않는다. `ResponseEntityExceptionHandler`
가 처리하는 20개 예외 중 이 목록에 없는 것들만 새로 `handleExceptionInternal` 을 거친다.

`resolve()` 가 `null` 을 반환하는 상태 코드(406/413/415/503 등)는 지금 매핑하지 않는다. 이 앱은
멀티파트 업로드·콘텐츠 협상·비동기 컨트롤러가 없어 해당 예외들이 사실상 발생하지 않는다. 발생하면
그때 `ErrorCode` 를 추가한다 — 지금 추가하는 건 규칙 6(안 바뀔 걸 미리 만들지 않는다) 위반이다.

### 경계에서의 처분 세 가지

바깥 예외를 받으면 셋 중 하나를 고른다. 기준은 **"호출자가 이걸 받아서 할 수 있는 게 있나?"** 다.

| | 언제 | 예 |
| --- | --- | --- |
| **변환해서 올린다** | 호출자가 판단해야 하는 실패 | `LiveKitCalls` → `LiveKitCommunicationException` |
| **값으로 바꾼다** | 실패가 정상 결과 중 하나 | `WebPushSender` → `PushSendResult.FAILED` |
| **삼킨다** | 이미 늦었다. 올려봐야 할 게 없다 | `HostTransferService` 의 best-effort LiveKit 갱신 |

## 근거 (Rationale)

- **예외가 코드를 들고 있으면 순환이 끊긴다.** 핸들러가 타입을 볼 필요가 없어져 `global` → 도메인
  import 13개가 사라진다. 남는 것은 도메인 → `global` 한 방향뿐이고, 이것이 공유 커널의 정상 형태다.

- **`ErrorCode` 가 `HttpStatus` 를 들고 있어 domain 이 HTTP 를 알게 된다 — 받아들인다.**
  [0001](0001-domain-first-package-structure.md) 규칙 1 과 부딪히는 지점이다. 그럼에도 허용하는
  이유는 JPA 애노테이션을 domain 에 허용한 것과 같다. 피하려면 domain 예외를 application 이 잡아
  변환해야 하는데, 그 코드가 지금 지우려는 240줄의 축소판이다. 대가가 이득보다 크다.
  영향받는 곳은 `meeting/domain` 의 예외 2개뿐이다.

- **예외 클래스 22개를 유지하는 이유.** production 코드에서 이 예외들을 `catch` 하는 곳은 0곳이다.
  즉 얘들은 제어 흐름이 아니라 **어휘**다. `throw new MeetingFullException()` 은 규칙이 이름에
  있지만 `throw new BusinessException(MEETING_006)` 은 enum 상수에 숨는다. 규칙 4가
  `setStatus(CANCELED)` 대신 `cancel()` 을 요구하는 것과 같은 이유다. 테스트 60여 개가 타입으로
  단언하고 있는 것도 그 어휘가 실제로 쓰이고 있다는 증거다.

- **DispatcherServlet 바깥은 `ErrorResponseWriter` 가 담당한다.** 필터와 Security 의 인증·인가
  핸들러는 `@RestControllerAdvice` 가 닿지 않아 응답을 직접 써야 한다. 그 조립을
  `global.ErrorResponseWriter` 하나로 모아, 바깥에서도 같은 형식과 같은 4xx 로그 규칙이 나가게
  한다. `JwtAuthenticationFilter` 는 `JwtException` 을 `AUTH_001`(401)로, 그 외 런타임 예외는
  `ERROR` 로그와 함께 `COMMON_500` 으로 넘긴다 — 핸들러 안쪽과 같은 모양이다.

  **버린 대안 — `HandlerExceptionResolver` 를 필터에 주입해 전역 핸들러로 넘기기.** 렌더링 지점이
  하나로 줄어들지만, MVC 내부 API 를 필터가 들고 있어야 하고 매칭 실패 시 `null` 을 반환해 아무것도
  쓰지 않는 조용한 실패(빈 200)를 널 가드로 막아야 한다. 두 지점의 형식은 `ErrorResponse.of` 를
  함께 쓰므로 어차피 어긋나지 않는다.

- **fallback 핸들러가 상한 규칙의 유일한 검증 수단이다.** 상한을 정했으면 넘는 것을 볼 수 있어야
  한다. `BusinessException` 이 아닌 것이 핸들러에 도달했다는 건 경계 어딘가가 뚫렸다는 뜻이므로,
  `ERROR` 로 남겨 규칙을 관측 가능하게 만든다. 없으면 규칙은 문서에만 존재한다.

- **`notification` 의 직렬화 실패는 삼키지 않고 던진다.** [0006](0006-notification-domain-dependency.md)
  이 "발송 실패가 호출자를 롤백시키는 것"을 피할 압력으로 들었지만, 그것은 *네트워크 발송* 실패고
  `WebPushSender` 가 이미 `PushSendResult.FAILED` 값으로 처리한다. 직렬화는 I/O 이전이고,
  `Payload` 는 String 3개짜리 record 라 실패가 도달 불가능하다 — 도달했다면 버그다. 삼키면 "알림이
  안 왔다"로 조용히 끝나므로 처분 1번(변환해서 올린다)이 맞다.

- **로그는 상태 코드로 갈린다 — 5xx 는 `ERROR` + 스택트레이스, 4xx 는 `WARN` 한 줄.**
  변환됐다는 것과 우리 잘못이 아니라는 것은 다른 얘기라서, `COMMON_500` 을 다는 예외
  (`LiveKitCommunicationException`·`PushPayloadSerializationException`)가 로그 없이 500 만
  내려주면 fallback 을 둔 의미가 없다. 반대로 4xx 는 정상 흐름이고 원인이 `code` 에 다 들어 있어
  스택트레이스가 소음이다. 다만 이 프로젝트는 액세스 로그를 켜지 않아서, 한 줄도 안 남기면 4xx 가
  어디에도 기록되지 않는다 — "프론트가 403 을 받았는데 `MEETING_004` 였나 `MEETING_005` 였나"를
  확인할 수 없다. 그래서 4xx 는 `WARN` 한 줄을 남긴다.

  상태 코드로 판단하므로 예외를 추가할 때 따로 챙길 것이 없다. 4xx 로그는 `build()` 한 곳에 있어
  검증 실패(`COMMON_001`)와 카테고리 오타(`DOC_003`)까지 같이 커버된다.

- **`JwtAuthenticationFilter` 의 `catch (Exception)` 을 좁히는 이유.** 지금은
  `NullPointerException` 같은 서버 버그도 401 로 나가 "토큰 만료"로 위장된다. 인증 실패와 버그는
  다른 사건이므로 다르게 보여야 한다.

- **`ErrorResponseException` 하나만 잡는 방법을 버렸다.** Spring 6 에서 `NoResourceFoundException`
  등 일부 MVC 예외는 `ErrorResponse` 인터페이스를 구현하지만, `MethodArgumentTypeMismatchException`
  은 `TypeMismatchException`(spring-beans) 하위 타입이라 구현하지 않는다. 타입 하나만 잡으면 나머지
  절반을 놓친다. `ResponseEntityExceptionHandler` 를 상속하면 Spring 이 이미 분류해 둔 20개 예외
  전부가 `handleExceptionInternal` 한 곳으로 모여, 매핑을 빠짐없이 한 곳에서 관리할 수 있다.

## 결과 (Consequences)

- `GlobalExceptionHandler` 는 240줄 → 약 60줄. 도메인 예외 추가 시 `global` 을 고칠 일이 없어진다.
- 도메인 예외는 반드시 `BusinessException` 을 상속하고 `ErrorCode` 를 선언해야 한다. 빠뜨리면
  fallback 이 잡아 500 을 내고 `ERROR` 로그가 남는다 — 조용히 실패하지 않는다.
- 새 외부 의존성을 붙일 때 **경계 파일을 먼저 만들어야 한다**(`LiveKitCalls` 형태). 그 파일 밖으로
  라이브러리 예외가 나가면 규칙 위반이다.
- `ErrorCode` enum 이 커질수록 여러 도메인이 한 파일을 함께 고치게 된다. 도메인별로 쪼개는 것은
  API 명세(노션)와 1:1 인 지금 형태의 이점이 더 커서 하지 않는다. 병합 충돌이 잦아지면 재검토한다.
- `global` → `document.domain.DocumentCategory` 간선 하나는 남는다. Jackson 이 도메인 코드가 돌기
  전에 던져 실어 보낼 예외가 없다. 13개에서 1개로 줄인 것으로 충분하다고 본다.
- 상한 규칙 중 "도메인끼리 직접 import 하지 않는다"는 의존성 테스트로 강제한다. 현재
  `minutes/application/MeetingMinutesService` 가 `meeting.application.NotProjectMemberException`
  을 import 하고 있어 이 테스트는 도입 즉시 실패한다. `MINUTES_003` 을 새로 만들지, 회의록 권한
  오류를 `MEETING_004` 로 두는 것이 명세 의도인지 확인이 필요하다 — 별도 결정으로 남긴다.
- `meeting` 과 `document` 에 `NotProjectMemberException` 이 둘 있는 중복은 이 ADR 로 해소되지
  않는다. 핸들러가 타입을 보지 않게 되어 위험은 사라지지만, 두 코드(`MEETING_004`/`DOC_004`)가
  API 명세에 별개로 박혀 있어 합치려면 프론트 계약이 바뀐다. 별도 결정으로 남긴다.
- `docs/todo.md` 3번 항목의 `COMMON_005`(405) 는 이 ADR 로 해소된다. `COMMON_002`(401)·`COMMON_003`
  (403) 은 `SecurityConfig`/`AccessDeniedHandler` 쪽 문제라 별개로 남는다.
- 406/413/415/503 은 `resolve()` 가 매핑하지 않아 Spring 기본 `ProblemDetail` 바디로 나간다 —
  [0004](0004-common-error-response.md) 의 "매핑되지 않은 예외는 기본으로 떨어진다" 는 제약을
  그대로 이어받는다. 멀티파트 업로드·콘텐츠 협상·비동기 컨트롤러가 생기면 그때 `ErrorCode` 를
  추가하고 `resolve()` 를 넓힌다.

## 관련 (Related)

- [0001. 도메인 우선 패키지 구조](0001-domain-first-package-structure.md) — 규칙 1·3 과의 충돌을 여기서 명시적으로 허용한다
- [0004. 공통 예외 응답 형식](0004-common-error-response.md) — 이 ADR 은 그 형식을 실어 나르는 방법을 정한다
- [0005. 회의 종료의 DB·LiveKit 정합성 처리](0005-meeting-end-consistency.md) — best-effort 처분의 선례
- [0006. 알림 도메인 의존 방식](0006-notification-domain-dependency.md) — 알림 실패를 삼키는 근거
