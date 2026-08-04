# 0013. 외부 시스템 연결은 `application` 이 소유한 포트 뒤에 둔다

- 날짜: 2026-07-29
- 상태: Proposed

## 맥락 (Context)

세션 녹음을 붙이면서 `application` 의 유스케이스(`SessionRecorder`)가 LiveKit Egress 라는 외부 API 를
불러야 했다. 여기서 규칙 1과 규칙 6이 정면으로 부딪혔다.

- **규칙 1**은 `presentation`·`infrastructure` → `application` → `domain` 으로, 의존이 안쪽으로만
  흐르라고 한다. 이는 클린 아키텍처의 의존 규칙과 같다.
- **규칙 6**(당시 문구)은 "인터페이스는 구현체가 둘이 될 때 만든다"였다.

`application` 이 `infrastructure` 클래스를 직접 import 하면 규칙 1을 어긴다. 인터페이스를 만들면
규칙 6을 어긴다. **둘 다 지킬 방법이 없다.**

기존 코드에는 이미 두 갈래가 섞여 있었다.

- `domain/*Repository` 는 인터페이스가 `domain` 에 있고 구현을 Spring Data 가 만든다 — 방향이 뒤집혀 있다.
- `notification/application/SendPushService` 는 `notification/infrastructure/WebPushSender` 를 직접
  import 한다 — 방향이 바깥으로 나가 있고, `WebPushSender` 가 다시 `application` 의 `PushSendResult` 를
  import 해서 패키지 순환까지 있다.

즉 영속성에는 의존 역전을 적용했고 외부 API 에는 적용하지 않은 **비대칭** 상태였다.

## 결정 (Decision)

`application` 이 바깥 세계를 불러야 하면 **`application` 에 포트 인터페이스를 선언하고
`infrastructure` 가 구현한다. 구현체가 하나여도 만든다.**

첫 적용은 `meeting/application/RoomRecorder` ← `meeting/infrastructure/LiveKitEgressClient` 다.
규칙 6은 판단 기준을 "구현체 개수"에서 "지금 만들 이유가 있는가"로 바꿔 다시 썼고,
"지금은 하지 않는 것" 표에서 포트/어댑터 행을 지웠다.

## 근거 (Rationale)

- **규칙 1이 뼈대다.** 규칙 6은 "불필요한 추상화를 만들지 말라"는 취지인데, 포트는 그 취지가
  말하는 불필요한 추상화가 아니다. 포트는 변형 가능성에 대비하는 게 아니라 **의존 방향을 뒤집기
  위한 것**이라 목적 자체가 다르다. 같은 자로 잴 수 없었던 것이 충돌의 원인이었다.
- **비대칭을 없앤다.** Repository 는 이미 포트다. 외부 API 만 예외로 두면 "언제 뒤집고 언제 안
  뒤집는지"를 매번 다시 판단해야 한다.
- **`application` 에서 벤더 이름이 사라진다.** 인터페이스는 우리 언어로 짓는다(`RoomRecorder`).
  기술 이름이 인터페이스에 들어가면 방향을 뒤집은 게 아니라 이름만 한 겹 씌운 것이다.
- **버린 대안 — 직접 의존 + 규칙 1에 예외 명시**: 코드는 가장 적다. 그러나 규칙 1은 클린
  아키텍처의 의존 규칙을 그대로 옮긴 것이라, 여기에 예외를 붙이는 것은 한 줄 추가가 아니라
  아키텍처를 부분적으로 포기한다는 선언이다. 그 대가로 얻는 것이 인터페이스 파일 하나를
  아끼는 것뿐이다.
- **"테스트 더블이 두 번째 구현체"라는 논거는 여기서 약하다.** Mockito 는 클래스도 목킹하므로
  테스트만을 위해서라면 인터페이스가 필요 없다. 포트를 두는 이유는 어디까지나 방향이다.

## 결과 (Consequences)

- `application` 은 `io.livekit` 을 컴파일 의존하지 않는다. LiveKit 을 교체하거나 녹음 방식을
  바꿔도 `infrastructure` 한 곳만 바뀐다.
- 외부 연결 하나마다 파일이 하나 늘고, "정의 → 구현" 점프가 생긴다. 받아들이는 비용이다.
- **포트의 실패 표현은 그 실패가 유스케이스의 실패인지로 정한다.** 실패해도 유스케이스가
  성공으로 끝나야 하면 **결과값**으로 알린다 — `RoomRecorder` 는 `Optional` 을 돌려주고,
  녹음이 안 걸려도 회의는 시작된다. 녹음은 회의의 부수 기능이라 계속할지 말지를 유스케이스가
  정해야 하는데, 그 정책을 `infrastructure` 가 대신 정하면 선택권을 잃는다.
  반대로 그 실패가 곧 유스케이스의 실패면 **예외**로 알린다(`SpeechTranscriber`). 이때 예외
  타입은 부르는 쪽이 **다음에 무엇을 할지 정할 수 있는 단위**로 가른다 — 재시도할지, 포기할지,
  사용자에게 무엇을 안내할지. HTTP 상태를 다시 들여다보게 만들지 않는 것이 목적이다.
- **`WebPushSender` 는 이 결정을 따르지 않은 채 남는다.** `notification` 의 application ↔
  infrastructure 순환도 그대로다. 이 브랜치 범위 밖이라 손대지 않았고, 별도 작업으로 정리해야
  한다. 그때까지 코드베이스에 두 방식이 공존한다.

## 관련 (Related)

- [0001. 도메인 우선 패키지 구조](0001-domain-first-package-structure.md)
- [0006. 알림 도메인 의존 방식](0006-notification-domain-dependency.md) — `WebPushSender` 가 이
  결정을 따르지 않은 채 남아 있는 자리
- [0014. 챗봇 연동은 얇게 둔다](0014-thin-project-assistant-integration.md) — 실패 표현이
  "예외" 쪽으로 갈리는 세 번째 사례(`ProjectAssistant`)
