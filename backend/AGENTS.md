# 코드 구조 규칙

이 문서는 **확장 가능하고 바꾸기 쉬운 코드**를 만들기 위한 규칙이다.
DDD 용어를 알 필요는 없다. 아래 규칙만 지키면 결과적으로 그 구조가 된다.

규칙이 현실과 안 맞으면 규칙을 고친다. 코드를 규칙에 억지로 맞추지 않는다.

## 패키지

```
com.ssafy.secome
├─ member/          ← 도메인이 먼저, 레이어가 나중
│  ├─ domain/
│  ├─ application/
│  ├─ presentation/
│  └─ infrastructure/
├─ auth/
├─ global/          ← Spring 설정과 횡단 관심사 (SecurityConfig, 예외 응답 체계)
└─ support/         ← 도메인 언어가 없는 기술 기능 (support/storage 등)
```

`controller/`, `service/`, `dto/` 처럼 **레이어를 최상위로 두지 않는다.** 그렇게 나누면
"회원 기능"이 네 폴더에 흩어져서, 나중에 도메인 단위로 떼어낼 수 없다.

| 레이어 | 하는 일 | 대표 파일 |
| --- | --- | --- |
| `domain` | 규칙과 상태. 이 도메인의 말(用語)로만 쓰여 있다 | `member/domain/Member.java` |
| `application` | 도메인 객체를 조합해 하나의 유스케이스를 완성한다 | `member/application/MemberRegistrationService.java` |
| `presentation` | HTTP 를 도메인 요청으로 번역한다 | `auth/presentation/JwtAuthenticationFilter.java` |
| `infrastructure` | 바깥 세계(외부 API, 라이브러리) 연결 | `auth/infrastructure/JwtProvider.java` |

### `global` 과 `support` 가르는 기준

둘 다 도메인이 아니지만 하는 일이 다르다. **`global` 은 Spring 에게 하는 말이고, `support` 는
우리가 부르는 기능이다.**

| | `global` | `support` |
| --- | --- | --- |
| 무엇이 있나 | 설정, 빈 생성, 횡단 관심사 | 기능 구현 (부를 메서드가 있다) |
| 누가 부르나 | 아무도 — Spring 이 읽는다 | 도메인의 `application` |
| 예 | `SecurityConfig`, `LiveKitConfig`, `GlobalExceptionHandler` | `support/storage/FileStorage` |

`support` 에 무엇을 넣기 전에 **어느 도메인의 일도 아닌지 먼저 확인한다.** 한 도메인만 쓰는
것이면 그 도메인의 `infrastructure` 로 간다 — `support` 는 도메인 둘 이상이 같은 기술 기능을
필요로 할 때만 쓴다. 그렇지 않으면 `support` 가 잡동사니가 된다.

`support` 는 도메인이 아니라서 그 안에 `application` / `infrastructure` 를 두지 않는다. 대신
**바깥 이름이 새어 나가지 않게 인터페이스를 앞에 둔다** — 부르는 쪽은 `FileStorage` 만 보고,
벤더 이름은 구현 파일 안에만 있다. 여기서는 컴파일러가 방향을 막아 주지 않으므로 이 규율은
사람이 지킨다.

`support` 는 도메인을 **import 하지 않는다.** 하면 규칙 3(순환 금지)이 무너진다.

## 규칙

**1. 의존은 안쪽으로만 흐른다.**
`presentation`, `infrastructure` → `application` → `domain`.
`domain` 패키지의 클래스는 다른 레이어를 **import 하지 않는다.**

> 예외: `domain` 에 JPA 애노테이션(`@Entity`, `@Column`)은 허용한다. 분리하려면 도메인
> 객체와 영속 객체를 따로 두고 매핑 코드를 써야 하는데, 지금 규모에선 그 비용이 더 크다.
> 하지만 `@Service`, `@Component`, `@Transactional` 같은 **Spring 애노테이션은 domain 에
> 넣지 않는다.** 이건 타협할 이유가 없다.

**2. 도메인끼리는 `application` 을 통해서만 대화한다.**
다른 도메인의 엔티티(`Member`)를 직접 가져다 쓰지 않는다. 대신 `record` 로 된 Command 를
넘긴다. 변환 책임은 **부르는 쪽**이 진다.

```java
// auth/infrastructure/OAuth2UserService.java — 이 형태를 따른다
private SocialMemberRegisterCommand toCommand(OAuthUserInfo userInfo) {
    return new SocialMemberRegisterCommand(userInfo.provider(), userInfo.oauthId(), userInfo.email());
}
```

엔티티를 그냥 넘기면 `member` 의 필드 하나 바꿀 때 `auth` 가 같이 깨진다. Command 는 그
연결을 끊어주는 유일한 지점이다.

**3. 도메인 간 순환 금지.**
`auth` 가 `member` 를 쓰면, `member` 는 `auth` 를 쓰지 않는다. 서로 물면 둘 다 손댈 수
없는 덩어리가 된다. 양방향이 필요해 보이면 대개 설계가 틀린 것이니 먼저 상의한다.

**4. 엔티티에 setter 를 만들지 않는다.**
생성은 정적 팩토리(`Member.register(...)`), 변경은 **의도가 드러나는 메서드**로 한다.
`setStatus(CANCELED)` 대신 `cancel()`. setter 가 열려 있으면 "언제 어디서 바뀌는지"를
아무도 추적할 수 없다.

**5. 함수 하나는 한 가지 일만 한다.**
함수 설명에 "그리고"가 들어가면 쪼갠다. 이름을 짧게 못 짓겠으면 두 가지를 하고 있는 것이다.

**6. 추상화는 지금 이유가 있을 때만 만든다.**
"나중에 바뀔지도 몰라서"는 근거가 아니다. 만들 게 하나뿐인 팩토리, 안 바뀌는 값의 설정,
호출부가 하나뿐인 내부 인터페이스는 만들지 않는다. 실제로 필요해지면 그 자리에서 뽑아내면 된다.

인터페이스를 만드는 근거는 둘뿐이다.

1. **구현체가 실제로 둘 이상이다.**
2. **의존 방향을 뒤집어야 한다.** `application` 이 바깥(외부 API, 메시징 등)을 불러야 할 때,
   규칙 1을 지키려면 `application` 이 인터페이스를 선언하고 `infrastructure` 가 구현하는 수밖에
   없다. **이때는 구현체가 하나여도 만든다.**

> 2번의 인터페이스는 부르는 쪽 `application` 에 둔다. 도메인 둘 이상이 같은 바깥을 부를 때만
> `support` 로 올린다 — 위 "`global` 과 `support` 가르는 기준" 참고. 위치는 달라도 근거는
> 2번 그대로다: 도메인이 벤더 이름에 의존하지 않게 한다.

2번은 개수가 아니라 **방향**의 문제다. "구현체가 하나뿐이니 지우자"가 성립하지 않는다.
인터페이스는 부르는 쪽에 두고 **우리 언어로** 이름 짓는다 — `RoomRecorder` 이지
`LiveKitEgressClient` 가 아니다. 기술 이름이 인터페이스에 들어갔다면 방향을 뒤집은 게 아니라
이름만 한 겹 씌운 것이다.

> `domain` 의 `*Repository` 인터페이스가 이미 2번이다. 구현은 Spring Data 가 만들지만 우리는
> 인터페이스만 보고, 그래서 `domain` 이 JPA 를 모른다.

**7. `@Transactional` 은 `application` 에만 붙인다.**
트랜잭션 경계 = 유스케이스 경계. `domain` 이나 `presentation` 에 붙었다면 책임이 잘못
놓인 것이다.

## 새 기능을 만들 때 순서

1. **어느 도메인의 일인가?** 기존 도메인에 없으면 새 패키지를 만든다.
2. `domain` 에 규칙을 먼저 쓴다. DB, HTTP 는 아직 생각하지 않는다.
3. `application` 에 유스케이스 하나를 함수 하나로 만든다.
4. `presentation` / `infrastructure` 로 바깥에 연결한다.

3번에서 함수 이름이 안 나오면 요구사항이 덜 정해진 것이다. 코드보다 그걸 먼저 정리한다.

## 스키마 마이그레이션

파일명은 `V<타임스탬프>__<설명>.sql` 이다. 타임스탬프는 파일을 만든 시각의 UTC
`yyyyMMddHHmmss` 다.

```
V20260729080921__add_session_recording.sql
```

**순번(`V7`, `V8` …)을 쓰지 않는다.** 브랜치를 나눠 동시에 작업하면 서로 다른 브랜치가 같은 번호를
집게 되고, 머지된 뒤에야 Flyway 가 중복 버전으로 부팅에 실패한다. 충돌을 만든 쪽이 아니라 나중에
머지한 쪽이 고쳐야 하는 종류의 문제다. 타임스탬프는 같은 초에 두 파일을 만들지 않는 한 겹치지 않는다.

이미 적용된 `V1`~`V6` 은 그대로 둔다. 적용된 마이그레이션의 버전을 바꾸면 Flyway 가 기록과
파일을 못 맞춘다. 타임스탬프는 순번보다 항상 큰 수라 순서도 그대로 유지된다.

## 지금은 하지 않는 것

| 안 하는 것 | 도입 시점 |
| --- | --- |
| 멀티모듈 | 배포 단위를 나눠야 할 때. 위 규칙만 지키면 그때 폴더째 떼면 된다 |
| 도메인 이벤트 | 한 유스케이스가 도메인 3개 이상을 직접 호출하기 시작할 때 |
| CQRS, 이벤트 소싱 | 계획 없음 |

## 결정 기록 (ADR)

되돌리기 어렵거나 두고두고 영향을 주는 결정을 대화 중에 내리면, 그 이유를 `backend/docs/adr/` 에
남긴다. 무엇을·어떤 형식으로 쓰는지는 `backend/docs/adr/README.md` 를 따른다.

- **트리거**: 도메인 경계, 저장소·인증·외부 의존성 선택, 여러 대안 중 하나를 고른 결정, 일부러 **안 한**
  결정. 코드나 커밋 메시지로 충분한 사소한 건 만들지 않는다.
- **AI 는 먼저 알린다.** "이건 ADR 감이다" 싶으면 결정을 요약해 제안하고, **합의된 내용만** 초안으로
  쓴다. 임의로 쓰지 않는다 — 잘못 박제된 결정은 지우기가 더 번거롭다.
- 채택된 ADR 은 고치지 않는다. 바뀌면 새 ADR 로 대체(Superseded)한다.

## AI 에게

- 위 규칙과 어긋나는 코드를 발견하면 **고치기 전에 알린다.** 규칙이 틀렸을 수도 있다.
- 확신이 없으면 추상화를 넣지 말고 **질문한다.** 잘못된 추상화는 중복보다 되돌리기 어렵다.
- 기존 파일에 이미 있는 패턴을 먼저 찾는다. 비슷한 걸 새로 만들지 않는다.
- 설명이 코드보다 길어지면 설명을 지운다.
