# 0001. 도메인 우선 패키지 구조

- 날짜: 2026-07-21
- 상태: Accepted

## 맥락 (Context)

신규 백엔드다. 기능이 늘면서 코드를 어떻게 나눌지 기준이 필요했다. 흔한 레이어 우선 구조
(`controller/`·`service/`·`dto/` 를 최상위에 두는 방식)는 "회원 기능" 하나가 네 폴더에 흩어져,
나중에 도메인 단위로 떼어내기 어렵다.

## 결정 (Decision)

도메인을 최상위 패키지로 두고, 그 안에 `domain / application / presentation / infrastructure`
레이어를 둔다. 단일 모듈로 시작한다. 실무 규칙은 `backend/AGENTS.md` 가 관리한다.

## 근거 (Rationale)

- 기능(도메인)이 한곳에 응집돼, 나중에 배포 단위를 나눌 때 폴더째 떼면 된다.
- 의존을 안쪽(`domain`)으로만 흐르게 해 도메인을 프레임워크에서 독립시킨다.
- 규모 대비 **멀티모듈·전면 헥사고날(포트/어댑터)** 은 비용이 과하다(YAGNI). 실제로 필요해질 때 뽑는다.
- `domain` 에 JPA 애노테이션(`@Entity`, `@Column`)은 **허용**한다 — 영속 객체를 따로 두고 매핑하는 비용이
  지금 규모에선 이득보다 크다. 단 `@Service`·`@Component`·`@Transactional` 등 Spring 스테레오타입은 금지한다.

## 결과 (Consequences)

- (+) 도메인별로 이해·이동·삭제가 쉽다. 의존 방향이 고정돼 순환이 구조적으로 막힌다.
- (−) `domain` 이 JPA 에 약하게 결합된다(순수성 일부 포기). 레이어 우선에 익숙하면 적응이 필요하다.
- 제약: 도메인 간 대화는 `application` 경유 Command 로만 한다. 인터페이스는 구현체가 둘이 될 때 만든다(규칙 6).
  멀티모듈·도메인 이벤트·포트/어댑터는 트리거가 생기면 그때 도입한다.

## 관련 (Related)

- [0002. JWT·OAuth2 인증 모델](0002-jwt-oauth2-authentication.md)
- [0003. PostgreSQL 채택](0003-postgresql.md)
- [0004. 공통 예외 응답 형식](0004-common-error-response.md)

모두 이 구조 위에서 내린 결정이다.
