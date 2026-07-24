# secome backend

Spring Boot 3.5 / Java 21 / PostgreSQL 17

## 로컬 실행

PostgreSQL 은 저장소 루트의 `docker-compose.yml` 로 띄운다.

```bash
cd ..                     # 저장소 루트
cp .env.example .env      # 기본값 그대로 써도 동작한다
docker compose up -d      # PostgreSQL 17

cd backend && ./gradlew bootRun
```

`bootRun` 대신 IntelliJ 에서 `BackendApplication` 을 실행해도 동일하다.
`docker compose up -d` 는 최초 1회만 하면 되고, 이후에는 IDE 실행 버튼만 쓰면 된다.

확인:

```bash
curl localhost:8080/api/actuator/health
# {"status":"UP","components":{"db":{"status":"UP", ...
```

`db.status` 가 `UP` 이면 DB 연결까지 정상이다.

### 5432 포트가 이미 사용 중이라면

로컬에 PostgreSQL 이 설치돼 있으면 컨테이너와 충돌한다. 루트 `.env` 에서 포트만 바꾸면 된다.

```
DB_PORT=5433
```

`DB_PORT` 는 컨테이너의 호스트 포트와 앱의 접속 포트에 함께 걸려 있어서 이 한 줄이면
양쪽이 같이 옮겨간다.

### DB 를 초기 상태로 되돌리기

스키마가 꼬였을 때는 루트에서:

```bash
docker compose down -v && docker compose up -d
```

`-v` 가 있어야 데이터가 지워진다. `docker compose down` 만 하면 컨테이너만 사라지고
데이터는 `secome_postgres-data` 볼륨에 남는다.

## 설정 구조

| 파일 | 역할 |
| --- | --- |
| `application.yml` | 공통 설정. 시크릿은 절대 넣지 않는다 |
| `application-local.yml` | 로컬용. 모든 값에 기본값이 있어 `.env` 없이도 뜬다 |
| `application-prod.yml` | 운영용. 기본값 없음 — 환경변수가 비면 부팅에 실패한다 |

프로파일을 지정하지 않으면 `local` 로 동작한다.

`.env` 는 커밋하지 않는다. 필요한 키가 늘어나면 `.env.example` 에 이름만 추가해서 커밋한다.
루트의 `.env` 는 docker compose 와 Spring 양쪽이 함께 읽는다.

## 스키마 관리

`local`, `prod` 모두 `ddl-auto: validate` 다. 실제 스키마는 Flyway 마이그레이션
(`src/main/resources/db/migration/V*.sql`)이 만들고, Hibernate 는 엔티티와 스키마가
맞는지 검증만 한다. (테스트는 예외 — H2 인메모리를 매번 새로 만들고 버리므로
`ddl-auto: create-drop` 그대로 두고 Flyway 는 꺼둔다.)

JPA 매핑에는 `@ManyToOne`/`@OneToMany` 를 쓰지 않고 FK 를 `Long`/`UUID` 컬럼으로만
들고 있는 팀 컨벤션이라(N+1 회피), 참조 무결성은 애플리케이션이 아니라 마이그레이션의
`REFERENCES` 제약이 책임진다.

스키마를 바꿀 때:

1. 엔티티를 수정한다.
2. `src/main/resources/db/migration/` 에 `V{다음 번호}__{설명}.sql` 을 새로 추가한다.
   기존에 적용된 `V*.sql` 은 수정하지 않는다 — 체크섬이 깨져 부팅이 실패한다.
3. 로컬은 앱을 재시작하면 Flyway 가 자동으로 새 마이그레이션을 적용한다.
