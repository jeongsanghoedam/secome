# 0003. PostgreSQL 채택

- 날짜: 2026-07-21
- 상태: Accepted

## 맥락 (Context)

SeCoMe 는 'AI 와 함께 만드는 살아있는 문서'를 만들기 위한 서비스이므로, 문서·회의 데이터에
유연한 스키마가 필요하고 향후 벡터 검색(임베딩 기반) 수요가 예상된다.

## 결정 (Decision)

데이터베이스를 PostgreSQL 로 채택한다.

## 근거 (Rationale)

- **벡터 검색 대비** — AI 협업을 위해 벡터 DB 가 필요해질 수 있다. PostgreSQL 은 `pgvector` 확장으로 같은 DB 안에서
  벡터 검색을 처리할 수 있어, 별도 벡터 저장소를 두지 않아도 된다.
- **JSON 유연성** — `JSONB` 로 반정형 데이터를 유연하게 저장·질의할 수 있다.
- 종합적으로 MySQL 보다 확장 여지가 넓다고 판단했다.

## 결과 (Consequences)

- (+) 관계형 + 벡터(`pgvector`) + 문서(`JSONB`) 를 단일 DB 로 커버할 여지가 생긴다.
- (−) 팀에 PostgreSQL 운영 지식이 요구되고, 방언에 일부 종속된다.
- 제약: 테스트/CI 는 H2 를 `MODE=PostgreSQL` 로 맞춰 운영과 방언 차이를 줄인다. 단 `pgvector` 같은 확장 기능은
  H2 로 검증할 수 없으므로, 해당 기능은 실제 PostgreSQL 통합 테스트가 필요하다.

## 관련 (Related)

- [0001. 도메인 우선 패키지 구조](0001-domain-first-package-structure.md)
