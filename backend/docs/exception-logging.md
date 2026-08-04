# 예외 로그: 누가 무엇을 남기나

**왜** 이렇게 정했는지는 [ADR 0010](adr/0010-exception-boundary-and-ceiling.md) 에 있다.
이 문서는 **지금 코드가 실제로 어떻게 도는지**를 적는다. 코드가 바뀌면 여기도 바꾼다.

## 한 줄 요약

> 5xx 는 **예외 객체를 들고 있는 쪽**이 `ERROR` + 스택트레이스로 남긴다.
> 4xx 는 **응답을 조립하는 쪽**(`build()` / `ErrorResponseWriter`)이 `WARN` 한 줄로 남긴다.

`build()` 의 `if (!is5xxServerError())` 는 "5xx 는 찍지 마라"가 아니라
**"5xx 는 여기 오기 전에 이미 찍혔다"** 는 뜻이다. 그 전제가 깨지면 아무 데서도 안 남는다.

## 먼저: 예외 객체와 `ErrorCode` 는 다르다

| | 정체 | 아는 것 | 모르는 것 |
| --- | --- | --- | --- |
| **예외 객체** (`e`) | 자바 `Throwable` 인스턴스 | **스택트레이스** — 어느 파일 몇 줄에서 터졌나 | HTTP 상태 |
| **`ErrorCode`** | 응답 규격 enum | `HttpStatus` + 코드 문자열 + 사용자용 메시지 | **어디서 터졌는지** |

```java
log.error("알 수 없는 예외가 발생했습니다: {} {}", method, uri, e);
//                                                            ^ 마지막 Throwable 인자
```

SLF4J 는 마지막 인자가 `Throwable` 이면 포맷 자리에 끼우지 않고 **스택트레이스를 통째로 출력**한다.
`ErrorCode` 만 가진 `build()` 는 넘길 `Throwable` 이 없어서 `GET /api/... → 500 COMMON_500`
한 줄밖에 못 찍는다. 500 에서 정작 필요한 "어디서 터졌나"가 빠진 로그다.

> `BusinessException` 은 **둘 다**다 — 예외 객체이면서 `ErrorCode` 를 필드로 들고 다닌다.
> 그래서 `handleBusiness` 는 `e.getErrorCode()` 로 상태를 판단하고 같은 `e` 로 스택도 남길 수 있다.

## 진입점은 둘

```
                    ┌─ DispatcherServlet 안 ──→ GlobalExceptionHandler ─→ build()
요청 ─→ 필터 체인 ──┤
                    └─ DispatcherServlet 밖 ──→ ErrorResponseWriter
```

`@RestControllerAdvice` 는 필터와 Security 핸들러에 닿지 않는다. 그래서 바깥은
`ErrorResponseWriter` 가 같은 형식·같은 로그 규칙으로 직접 쓴다.

## 경로별 표

| 경로 | 무엇을 처리하나 | 5xx 로그 | 4xx 로그 |
| --- | --- | --- | --- |
| `handleBusiness` | `BusinessException` | ✅ `ERROR` + 스택 (`"서버 오류로 변환된 예외"`) | ✅ `build()` 의 `WARN` |
| `handleUnexpected` | 경계를 뚫고 나온 `RuntimeException` | ✅ `ERROR` + 스택 (`"알 수 없는 예외가 발생했습니다"`) | — (항상 `COMMON_500`) |
| `handleExceptionInternal` | Spring MVC 프로토콜 예외 | ✅ `ERROR` + 스택 (`"Spring MVC 예외가 {} 로 변환됐습니다"`) | ✅ `build()` 의 `WARN` |
| `ErrorResponseWriter` | 필터·Security 바깥 | 호출부가 남긴다 (`JwtAuthenticationFilter` 는 남김) | ✅ 자체 `WARN` |
| `SecurityConfig` 의 `authenticationEntryPoint` | 인증 실패 401 | — | ❌ **없음** ← 구멍 |

## 흐름 (`GlobalExceptionHandler`)

```
BusinessException ──→ handleBusiness
                        │ 5xx? → log.error(..., e)   ← 스택 여기서 나옴
                        ↓
RuntimeException ───→ handleUnexpected
                        │ 무조건 log.error(..., e)
                        ↓
MVC 프로토콜 예외 ──→ handleExceptionInternal
                        │ 5xx? → log.error(..., e)   ← 분기보다 앞. super 로 빠지는 503 도 덮는다
                        │ resolveErrorCode(status)
                        │   400·401·403·404·405·500 → ErrorCode
                        │   그 외(406·415 …) → null → 4xx? log.warn 후 super (build() 안 거침)
                        ↓
                      build(errorCode, request)
                        │ 4xx? → log.warn("{} {} → {} {}")
                        └──→ ErrorResponse 응답
```

## 왜 4xx 에 스택을 안 뜨나

4xx 는 버그가 아니라 **정상 흐름**이다. "초대받지 않은 회의에 들어오려 했다"는 설계대로 동작한
결과고, 원인은 `MEETING_005` 라는 코드에 다 들어 있다. 스택을 떠봐야 검사 코드 한 줄만 나온다.
양도 많아서 스택까지 뜨면 로그가 소음에 덮인다.

그래도 한 줄은 남긴다 — 이 프로젝트는 **액세스 로그를 켜지 않아서**, 안 남기면
"프론트가 403 을 받았는데 `MEETING_004` 였나 `MEETING_005` 였나"를 확인할 방법이 없다.

## 왜 5xx 에는 스택이 필요한가

5xx 는 **우리 쪽이 실패했다**는 뜻이다. `COMMON_500` 의 메시지는 "서버 오류가 발생했습니다" —
아무것도 알려주지 않는다. 원인은 예외 객체의 `cause` 사슬에만 있다.

`BusinessException` 이면서 5xx 인 것은 현재 셋뿐이고, 전부 외부 연동 실패를 경계에서 변환한 것이다.

- `LiveKitCommunicationException`
- `PushPayloadSerializationException`
- `AiServerCommunicationException`

## 고친 구멍

### `handleExceptionInternal` 이 5xx 를 조용히 삼키던 문제 (2026-07-30 수정)

이 경로는 스스로 로그를 안 남기면서 `resolveErrorCode(500)` 으로 5xx 를 만들어낼 수 있었다.
`HttpMessageNotWritableException`, `ConversionNotSupportedException` 등이 여기로 온다.
그래서 **500 이 나가는데 콘솔에 아무것도 안 찍혔다.**

실제 사고: `SessionResult.from` 이 lazy `Session.goals` 를 초기화하지 않은 채 DTO 에 담아
`GET /api/meetings/{id}/sessions` 가 직렬화 중 `LazyInitializationException` 을 냈다.
Jackson 이 이를 `HttpMessageNotWritableException` 으로 감싸 이 경로로 보냈고, 로그가 한 줄도
남지 않아 원인을 찾는 데 오래 걸렸다.

지금은 `handleExceptionInternal` 진입부에서 5xx 면 자기가 들고 있는 `Exception e` 와 함께
`log.error` 를 남긴다. `build()` 에 로그를 몰아넣지 않은 이유는 `resolveErrorCode` 가 `null` 을
반환해 `super` 로 빠지는 406·415·503 이 `build()` 를 아예 통과하지 않기 때문이다. 그래서 분기보다
**앞**에 둔다.

같은 이유로 매핑이 없는 4xx(406·415 등)도 `super` 로 빠지기 직전에 `WARN` 한 줄을 남긴다.
안 그러면 `build()` 의 4xx 로그도 안 붙어 아무 데도 기록되지 않는다. 5xx 는 위에서 이미
`ERROR` 로 남겼으므로 이 분기에서 제외해 중복을 막는다.

네 경로 모두 요청 하나당 정확히 한 줄이 남는다(실측).

```
매핑되지 않은 상태로 응답합니다: PUT /api/meetings/1/sessions → 415
매핑되지 않은 상태로 응답합니다: GET /api/meetings/1 → 406
PUT /api/meetings/1/sessions → 400 COMMON_001
Spring MVC 예외가 500 로 변환됐습니다: GET /api/meetings/1/sessions
```

## 알려진 구멍 (2026-07-30 기준, 미수정)

### 1. 401 이 어디에도 안 남는다

`SecurityConfig` 의 `authenticationEntryPoint` 는 `response.sendError(401)` 을 부른다.
`ErrorResponseWriter` 를 거치지 않아 로그도 없고, 응답 바디도 `ErrorResponse` 가 아니라
Spring Boot 기본 형식(`{"timestamp":...,"status":401,"error":"Unauthorized",...}`)이다.
프론트가 `code` 를 못 받는다.

### 2. 4xx `WARN` 이 `e.getMessage()` 를 안 찍는다

`BusinessException` 의 메시지 생성자 주석은 "**로그에 남길 맥락**(어떤 ID였는지)이 있을 때"라고
말하고, `NotMeetingParticipantException` 이 그 용법대로 `"회원 3 는 해당 회의의 참가자가 아닙니다."`
를 담는다. 그런데 `build()` 의 `WARN` 은 method·uri·status·code 만 찍어서 그 맥락이 어디에도 안
남는다. 생성자가 존재하는 이유가 로그에서 실현되지 않는 상태다.

### 3. 406·415 는 응답 바디가 `ProblemDetail` 이다

`resolveErrorCode` 가 매핑하지 않아 Spring 기본 바디로 떨어진다. **로그는 남지만**(위 "고친 구멍"
참고) 바디에 `code` 가 없어 프론트가 분기할 수 없다.

```
HTTP 415
{"type":"about:blank","title":"Unsupported Media Type","status":415,
 "detail":"Content-Type 'application/x-www-form-urlencoded;charset=UTF-8' is not supported.", ...}
```

ADR 0010 은 "이 앱은 멀티파트 업로드·콘텐츠 협상·비동기 컨트롤러가 없어 해당 예외들이 사실상
발생하지 않는다"는 이유로 매핑하지 않기로 했다. **415 에 대해서는 이 전제가 틀렸다** — 그런 기능과
무관하게 클라이언트가 `Content-Type: application/json` 을 빠뜨리기만 해도 난다(위 응답은 실제로
`curl -X PUT -d ...` 로 재현한 것이다).

`ErrorCode` 를 추가하면 프론트 계약(노션 API 명세)이 바뀌므로 별도 결정으로 남긴다.

## 새 예외 핸들러를 추가할 때

1. `build()` 를 부르는가? → 4xx `WARN` 은 자동으로 붙는다.
2. 그 경로가 **5xx 를 만들 수 있는가?** → 그렇다면 `build()` 호출 **전에** `log.error(..., e)` 를
   직접 남겨야 한다. 안 하면 조용히 사라진다.
3. `DispatcherServlet` 바깥(필터·Security)인가? → `ErrorResponseWriter` 를 쓴다. 직접
   `response.sendError` 를 부르면 형식과 로그가 둘 다 어긋난다.

## 관련

- [ADR 0010. 예외 전략: 경계에서 변환하고, 레이어마다 상한을 둔다](adr/0010-exception-boundary-and-ceiling.md)
- [ADR 0004. 공통 예외 응답 형식](adr/0004-common-error-response.md)
