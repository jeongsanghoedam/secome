# 0007. 스키마 관리를 Flyway로 전환하고 FK를 DB 제약으로 명시

- 날짜: 2026-07-25
- 상태: Accepted

## 맥락 (Context)

팀 컨벤션상 새 JPA 엔티티는 `@ManyToOne`/`@OneToMany`를 쓰지 않고 FK를 평범한
`Long`/`UUID` 컬럼으로만 들고 있다(N+1 회피 목적, 관련: 아래). 그 결과 참조 무결성을
애플리케이션이 전혀 보장하지 않는다 — 어떤 테이블이 어떤 테이블을 참조하는지 스키마
어디에도 적혀 있지 않았다.

여기에 더해 `ddl-auto`(local: `create`, prod: `update`)는 컬럼/테이블 추가만 할 뿐
제약조건은 전혀 관리하지 않아서, FK를 지금 방식대로 두는 한 DB 레벨에서 관계를 강제할
방법이 아예 없었다. `0003-postgresql.md`도 "테스트/CI는 H2를 `MODE=PostgreSQL`로 맞춰
방언 차이를 줄인다"고 이미 전제하고 있어, Postgres 전용 마이그레이션 도구를 들이는 것과
방향이 맞는다. `README.md`에도 "실사용 데이터가 쌓이면 `validate`로 바꾸고 Flyway를
도입한다"는 전환 계획이 이미 적혀 있었다.

## 결정 (Decision)

Flyway를 도입해 `local`/`prod` 스키마 관리를 `ddl-auto: create`/`update`에서
`ddl-auto: validate` + `src/main/resources/db/migration/V*.sql`로 전환한다. 현재
엔티티가 암묵적으로 갖고 있던 FK 관계는 `V1__init_schema.sql`에서 `REFERENCES`로 명시한다.
테스트(H2, `ddl-auto: create-drop`)는 이 전환 대상에서 제외하고 Flyway를 끈다.

## 근거 (Rationale)

검토한 대안:

- **`ddl-auto: update`를 계속 쓴다** — 서비스 오픈 전 스키마가 자주 바뀔 때는 편했지만,
  컬럼 삭제·타입 변경·제약조건 변경을 전혀 못 한다는 한계가 이미 알려져 있었다(README에
  명시). FK를 걸고 싶어도 `update`로는 걸 방법이 없어 이번 목적과 근본적으로 안 맞는다.
- **JPA `@ManyToOne`/`@OneToMany`로 연관관계를 다시 매핑해 Hibernate가 FK를 만들게 한다** —
  N+1 회피를 위해 팀이 이미 명시적으로 자제하기로 한 패턴을 정면으로 되돌리는 것이라
  기각. 참조 무결성은 애플리케이션 매핑이 아니라 DB 제약만으로도 확보할 수 있고, 그쪽이
  이 팀 컨벤션과 충돌하지 않는다.
- **Liquibase 대신 Flyway** — 별도 비교 없이 Flyway로 정함. 마이그레이션이 순수 SQL이라
  팀이 이미 익숙한 형태이고(XML/YAML 정의 학습 비용 없음), README에 이미 "Flyway 도입"으로
  못박아 둔 상태였다.
- **baseline(기존 테이블에 `ALTER TABLE`로 제약만 추가) vs `V1`에서 전체 재정의** — prod가
  아직 배포 전이라 실데이터가 없음을 확인(2026-07-25)하고, `V1__init_schema.sql` 하나로
  스키마 전체를 `CREATE TABLE ... REFERENCES ...`로 새로 정의하는 쪽을 택했다. 데이터가
  쌓인 뒤였다면 baseline 방식이 맞았을 것이다.

## 결과 (Consequences)

- (+) DB가 참조 무결성을 강제한다 — 존재하지 않는 `project_id`로 `meeting`을 만드는 등의
  버그를 애플리케이션 코드가 아니라 DB가 막아준다.
- (+) 스키마 변경 이력이 git으로 추적된다. `ddl-auto: update`처럼 "지금 스키마가 정확히
  뭔지"를 실제 DB에 접속해야만 알 수 있는 상태에서 벗어난다.
- (−) 엔티티를 고칠 때마다 마이그레이션 SQL을 손으로 같이 써야 한다 — `ddl-auto`가
  자동으로 반영해주던 걸 이제 개발자가 직접 해야 한다(README "스키마 관리" 절에 절차
  기록).
- (−) 한 번 적용된 `V*.sql`은 수정하면 안 된다(체크섬 불일치로 부팅 실패) — 잘못 짠
  마이그레이션은 새 마이그레이션으로 고쳐야 하는 제약이 생긴다.
- 제약: 로컬 개발자는 이 전환 시점에 기존 `ddl-auto: create`로 만들어졌던 로컬 DB를
  한 번 리셋해야 한다(`docker compose down -v`) — 로컬 개발 데이터가 지워지는 동작이라
  각자 진행 전 인지가 필요하다.

## 관련 (Related)

- [0003. PostgreSQL 채택](0003-postgresql.md)
