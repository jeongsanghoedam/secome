# 0011. 핵심 문서·변경 초안(Draft)·변경 이력의 도메인 경계

- 날짜: 2026-07-28
- 상태: Proposed

## 맥락 (Context)

이번 스프린트에서 "회의 중 핵심 문서(요구사항 명세서, 기능 명세서 등 markdown 문서)를
AI가 분석해 섹션 단위 변경안을 만들고, 프로젝트 리더가 승인하면 실제 문서에 반영하고,
그 변경 이력을 조회"하는 기능을 구현한다(백엔드 티켓 9개 중 1·2·3·4·5·6번).

이 기능은 세 가지 새로운 개념을 요구한다: "핵심 문서"(일반 문서와 구분되는 문서),
"변경 초안(Draft)"(AI가 만든 섹션 단위 patch 제안), "변경 이력(ChangeHistory)"(승인된
변경의 기록). 기존 `Document`(`document/domain`)는 카테고리만 있는 평평한 엔티티라
이 개념들을 어디에 어떻게 붙일지 결정이 필요했다.

## 결정 (Decision)

**핵심 문서는 별도 엔티티가 아니라 `Document`에 `isCore: boolean` 필드를 추가하는
것으로 표현하고, `Draft`·`ChangeHistory`는 새 도메인을 만들지 않고 기존 `document`
도메인(`document/domain`, `document/application`) 안에 둔다.**

## 근거 (Rationale)

- **`isCore`를 `category`와 별개 필드로 둔 이유.** "핵심 문서"는 내용 분류
  (`SPECIFICATION` 등)가 아니라 "AI가 관리하고 임베딩 대상이 되는 문서인가"라는
  다른 축의 성질이다. `category`를 재활용하면 향후 SPECIFICATION이 아닌 문서를
  핵심 문서로 지정하려 할 때(또는 그 반대) 의미가 꼬인다.
- **별도 `CoreDocument` 엔티티를 만들지 않은 이유.** 핵심 문서는 생성/조회/수정
  라이프사이클이 일반 `Document`와 동일하고, Draft·ChangeHistory도 결국 `Document`의
  상태 변화를 기록하는 것뿐이다. 규칙 6(구현체가 둘이 될 때 분리한다) 기준으로,
  지금은 "일반 문서"와 "핵심 문서"라는 구현체가 둘이 아니라 같은 `Document`의 플래그
  차이일 뿐이라 분리할 이유가 없다.
- **`draft`를 별도 도메인으로 분리하지 않은 이유.** Draft/ChangeHistory는
  `Document.content`를 변경하는 유스케이스의 일부이고, 승인 로직도 결국
  `document/application`에서 `Document`를 직접 다뤄야 한다. 별도 도메인으로
  쪼개면 `document ↔ draft` 양방향 의존이 생길 위험이 크다(규칙 3 위반 소지).
  같은 도메인 안에 둬서 이 위험 자체를 없앤다.
- **검토했지만 버린 대안**: (1) `CoreDocument`를 `Document`와 별도 테이블로 —
  조회 시 항상 두 테이블을 조인해야 하고, "핵심 문서를 일반 문서로 되돌리기" 같은
  경계 이동이 생기면 마이그레이션이 필요해져 비용이 큼. (2) `draft` 최상위 도메인
  분리 — 지금 규모(엔티티 2개)에서는 패키지 하나 늘리는 비용이 얻는 것보다 큼.

## 결과 (Consequences)

- `document` 패키지가 `Draft`, `ChangeHistory` 두 엔티티만큼 커진다. 나중에 이
  파이프라인이 커져서(예: 문서 종류별로 승인 정책이 갈리는 등) 정말 별도 구현체가
  필요해지면, 그 시점에 규칙 6대로 분리한다 — 지금 미리 인터페이스를 만들지 않는다.
- Draft 승인/반려 권한은 프로젝트 **리더**로 한정한다
  (`ProjectMemberService.requireLeader` 재사용, 별도 권한 개념 신규 도입 안 함).
  소규모 팀 대상 서비스라 우선 리더로 좁혀두고, 필요해지면 넓힌다 — 지금 그 반대
  (모든 멤버 허용)로 시작하지 않는 이유는 되돌리기(넓히기)가 좁히기보다 항상 쉬워서다.
- `Document`에 `isCore` 컬럼이 하나 더 생기므로, 이후 문서 관련 쿼리·인덱스를 짤 때
  이 필드를 고려해야 한다.
- Draft/ChangeHistory 상세 스펙은
  `Desktop\SeCoMe_개인문서\superpowers\specs\2026-07-28-핵심문서-변경초안-승인-파이프라인-design.md`
  (팀 개인 문서 폴더, repo 밖) 참고.

## 관련 (Related)

- [0001. 도메인 우선 패키지 구조](0001-domain-first-package-structure.md) — 이 결정이
  따르는 상위 원칙(도메인 경계, 규칙 6)
