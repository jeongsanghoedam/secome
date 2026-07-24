# 0002. JWT·OAuth2 인증 모델

- 날짜: 2026-07-21
- 상태: Accepted

## 맥락 (Context)

회원 로그인이 필요하고, 클라이언트는 SPA(및 향후 모바일)다. 서버가 세션 상태를 들고 가면 수평 확장과
다양한 클라이언트 대응에 부담이 된다.

## 결정 (Decision)

세션리스 JWT(access + refresh, HS256 대칭키) 인증에 OAuth2 Google 소셜 로그인을 얹는다.
인증된 요청의 principal 은 `memberId`(`Long`) 로 둔다.

## 근거 (Rationale)

- **Stateless** — 서버가 무상태라 확장이 쉽고, 쿠키 세션 대신 `Authorization` 헤더로 실어 클라이언트에 독립적이다.
- **access / refresh 분리** — access 만료를 짧게 두고 refresh 로 재발급한다. 토큰 `typ` 클레임을 대조해 두 토큰의 혼용을 막는다.
- **Google scope 에서 `openid` 제외** — `openid` 가 있으면 Spring 이 OIDC 흐름을 타 `OidcUserService` 를 호출해,
  우리가 만든 `OAuth2UserService`(회원 매핑) 가 실행되지 않는다. 회원 생성/매핑을 우리가 제어하려고 일부러 뺐다.

## 결과 (Consequences)

- (+) 무상태 확장, 클라이언트 독립.
- (−) 서버가 발급된 토큰을 즉시 무효화하지 못한다 → 짧은 만료 + refresh 로 완화하고, 강한 무효화가 필요하면 블랙리스트를 추가한다.
- 제약: HS256 대칭키는 검증 주체가 하나일 땐 충분하지만, 여러 서비스가 토큰을 검증하게 되면 RS256(비대칭) 재검토가 필요하다.
  principal 에는 롤/권한이 없다 — 세분화된 인가가 필요해지면 그때 확장한다.

## 관련 (Related)

- [0001. 도메인 우선 패키지 구조](0001-domain-first-package-structure.md)
