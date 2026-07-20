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

`local`, `prod` 모두 현재 `ddl-auto: update` 다. 서비스 오픈 전이라 스키마가 자주 바뀌고,
매번 DDL 을 손으로 반영하는 비용이 더 크기 때문이다.

`update` 의 성질을 알고 쓸 것:

- 컬럼/테이블 **추가**만 한다. 이름이 바뀐 컬럼은 새 컬럼으로 추가되고 옛 컬럼은 남는다.
- 컬럼 **삭제·타입 변경·제약조건 변경**은 하지 않는다. 즉 엔티티와 실제 스키마는 시간이
  지날수록 조용히 벌어진다.

**전환 시점**: 실사용 데이터가 쌓여서 DB 를 다시 만들 수 없게 되면 `prod` 를 `validate` 로
바꾸고 Flyway 를 도입한다. 그 시점에 이미 벌어져 있는 드리프트를 한 번 정리해야 하므로,
전환을 너무 미루지 않는 편이 좋다.
