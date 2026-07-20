# secome

## 구조

| 경로 | 내용 |
| --- | --- |
| `backend/` | Spring Boot 3.5 / Java 21 API 서버 — [실행 방법](backend/README.md) |
| `docker-compose.yml` | 로컬 개발용 인프라 (PostgreSQL 17) |
| `.env.example` | 환경변수 템플릿. `cp .env.example .env` 후 사용한다 |

## 로컬 인프라

```bash
docker compose up -d     # PostgreSQL 기동
docker compose ps        # 상태 확인
docker compose down      # 컨테이너만 정리 (데이터는 볼륨에 남는다)
```

각 애플리케이션 실행 방법은 해당 디렉터리의 README 를 참고한다.
