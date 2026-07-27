# Secome AI API 서버 파이프라인 가이드

본 리포지토리의 `ai` 폴더는 **Secome (스마트 회의 및 협업 플랫폼)**의 AI 기능을 담당하는 **FastAPI 기반 경량화 게이트웨이 서버**입니다. 
무거운 로컬 GPU 연산을 분리하고 외부 LLM(GMS API)을 활용하여 빠르고 안정적으로 작동합니다.

## 1. 로컬 실행 방법

### 1.1. 환경 변수 세팅
프로젝트 최상단(`.env`)에 GMS API 키와 DB 접속 정보를 채웁니다. (루트 `.env.example` 참고)
```env
GMS_KEY=your_gms_api_key_here
# DB (기본값이 있어 로컬에서 그대로 쓸 거면 비워둬도 됨)
DB_HOST=localhost
DB_PORT=5432
DB_NAME=secome
DB_USERNAME=secome
DB_PASSWORD=secome
```

### 1.2. 가상환경 + 패키지 설치
```bash
cd ai
python -m venv .venv
# Windows(PowerShell): .venv\Scripts\Activate.ps1
# Windows(git bash):   source .venv/Scripts/activate
# macOS/Linux:         source .venv/bin/activate
# 로컬에서 bge-m3(로컬 임베딩)까지 쓸 경우
pip install -r requirements-local.txt

# GMS 임베딩(EMBEDDING_BACKEND=gms)만 쓸 경우 — torch 없이 가볍게
pip install -r requirements.txt
```
> 의존성이 두 파일로 나뉘어 있습니다. `requirements.txt` 는 서버 구동에 필요한 최소 패키지이고,
> `requirements-local.txt` 는 여기에 `sentence-transformers`(torch 포함, 2GB+)를 더합니다.
> 운영 컨테이너는 `requirements.txt` 만 설치하고 `EMBEDDING_BACKEND=gms` 로 돕니다.

### 1.3. 임베딩 모델 다운로드 (로컬 bge-m3, 최초 1회)
```bash
python scripts/download_embedding_model.py   # → ai/model/bge-m3 에 저장 (~2.3GB, git 미추적)
```
> `EMBEDDING_BACKEND=gms` 로 GMS 임베딩을 쓸 경우 이 단계는 건너뜁니다.

### 1.4. DB / pgvector 준비
- RAG 의미 검색을 쓰려면 PostgreSQL 에 `pgvector` 확장이 필요합니다.
- Docker 로 띄운다면 `pgvector/pgvector:pg17` 이미지를 쓰면 확장이 포함되어 있습니다. (루트 `docker-compose.yml`)
- `pgvector` 가 없어도 서버는 뜨며, **키워드(ILIKE) 검색으로 자동 폴백**합니다.

### 1.5. 서버 실행
```bash
uvicorn main:app --reload --port 7777
```
*   **기본 포트:** `7777`
*   **Swagger 문서:** `http://127.0.0.1:7777/docs`
*   **헬스체크:** `http://127.0.0.1:7777/health`
*   **테스트 UI**(개발용): `.env` 에 `ENABLE_TEST_UI=true` 설정 후 `http://127.0.0.1:7777/ai/test-all`

## 2. 제공하는 핵심 API 명세

AI 서버는 백엔드(Spring Boot)와 연동됩니다. 모든 엔드포인트는 JSON으로 요청·응답하며, **생성 결과는 저장하지 않고 반환만 합니다.** (저장은 백엔드 담당)

| 메서드/경로 | 모델 | 역할 |
| --- | --- | --- |
| `POST /ai/chat/completions` | gpt-4.1-nano | 실시간 RAG 챗봇 Q&A (Function Calling) |
| `POST /ai/meetings/pre-generate` | gpt-5 | 사전 회의록(가이드) 생성 |
| `POST /ai/meetings/section-summary` | gpt-4.1-nano | 식순 종료 시 1~2문장 즉시 중간 요약 |
| `POST /ai/meetings/section-revision` | gpt-5 | 최종 회의록 기반 식순 요약 사후 교정 |
| `POST /ai/meetings/final-summary` | gpt-5 | 최종 회의록 자동 생성 |
| `POST /ai/meetings/session-summary` | gpt-5 + RAG | 세션 종료 시 세션 요약 회의록 (세션 STT + 사전 회의록 + RAG 문서) |
| `POST /ai/meetings/template-recommend` | gpt-5 + RAG | 사전 맞춤형 회의 템플릿 추천 (유저 인풋 + RAG 핵심 문서) |
| `POST /ai/meetings/finalize` | gpt-5 + RAG | 회의 종료: 최종 회의록 + 핵심 문서 갱신 제안 (반환만) |

RAG는 PostgreSQL `pgvector`로 프로젝트 문서를 의미 검색하며, `pgvector`가 없으면 키워드(ILIKE) 검색으로 폴백합니다.

## 3. 전체 폴더 및 파일 구조 (Layered Architecture)

```text
ai/
  ├ main.py                     # FastAPI 진입점 (DB 풀 + pgvector 스키마 준비)
  ├ requirements.txt
  │
  ├ api/
  │   ├ urls.py                 # 라우터 등록
  │   └ views/
  │       ├ ai_views.py         # AI 엔드포인트
  │       └ home_views.py       # 테스트용 브라우저 UI (ENABLE_TEST_UI일 때만)
  │
  ├ core/
  │   ├ config.py               # 환경변수/모델/URL 설정
  │   └ database.py             # asyncpg 풀 + pgvector 스키마 준비(폴백 포함)
  │
  ├ schemas/
  │   └ ai_schemas.py           # Pydantic DTO
  │
  └ services/
      ├ ai_service.py           # 프롬프트 조립 + GMS(LLM) 호출 (nano/gpt-5)
      ├ db_queries.py           # DB 조회/인가 + 임베딩 SQL
      ├ embedding_service.py    # GMS 임베딩 호출 + pgvector 직렬화
      └ rag_service.py          # 임베딩 동기화 + 의미 검색(+키워드 폴백)
```

## 4. RAG(pgvector) 동작 방식

*   AI 서버가 소유하는 `document_embeddings` 테이블에 문서 임베딩을 저장한다. (백엔드의 `documents` 테이블은 건드리지 않음)
*   검색 시 프로젝트 문서 중 새로 추가/변경된 것만 자동으로 임베딩을 갱신(sync)한 뒤 의미 검색을 수행한다.
*   `pgvector` 확장이 없거나 권한이 부족하면 키워드(ILIKE) 검색으로 자동 폴백한다.
*   임베딩은 기본적으로 **로컬 `BAAI/bge-m3`(1024차원)** 모델로 생성한다.
    *   최초 1회 모델 다운로드가 필요하다: `python scripts/download_embedding_model.py` (→ `ai/model/bge-m3`에 저장, git 미추적)
    *   `EMBEDDING_BACKEND=gms` 환경변수로 GMS API(`text-embedding-3-small`, 1536차원)로 전환할 수 있다. (차원이 바뀌므로 `document_embeddings` 재생성 필요)

## 5. 간단한 테스트 방법

### 5.1. 헬스체크 (DB/GMS 없이도 동작)
```bash
curl http://127.0.0.1:7777/health
# → {"status":"ok"}
```

### 5.2. Swagger UI 로 테스트 (가장 쉬움)
1. `http://127.0.0.1:7777/docs` 접속
2. 원하는 엔드포인트 펼치기 → **Try it out** → 예시 JSON 수정 → **Execute**
3. 아래 Response 확인

### 5.3. 실시간 챗봇 (RAG) — curl 예시
```bash
curl -X POST http://127.0.0.1:7777/ai/chat/completions \
  -H "Content-Type: application/json" \
  -d '{
    "userPrompt": "우리 로그인 정책이 어떻게 돼 있어?",
    "memberId": 1,
    "projectId": 1,
    "context": "",
    "outputFormat": "chat"
  }'
# → {"summary": "..."}
```
> `memberId`/`projectId` 는 실제 DB 에 존재하고 멤버십이 있어야 RAG 문서 조회가 됩니다.
> (없으면 권한 없음으로 안내됩니다.)

### 5.4. 회의 요약 (gpt-5) — curl 예시
```bash
curl -X POST http://127.0.0.1:7777/ai/meetings/final-summary \
  -H "Content-Type: application/json" \
  -d '{
    "meetingTitle": "API 규격 확정 회의",
    "purpose": "로그인 방식 확정",
    "decisionGoal": "소셜 로그인 단일화",
    "transcripts": [
      {"speaker": "김철수", "content": "구글 로그인으로 단일화하죠.", "spokenAt": "10:05"},
      {"speaker": "이영희", "content": "네 동의합니다.", "spokenAt": "10:06"}
    ]
  }'
# → {"finalSummary": "# 최종 회의록 ..."}
```

각 엔드포인트의 요청/응답 필드는 `schemas/ai_schemas.py` 와 Swagger `/docs` 를 참고하세요.

## 6. 배포 (Docker)

### 6.1. 이미지 빌드 & 단독 실행
```bash
cd ai
docker build -t secome-ai:latest .

docker run -d --name secome-ai \
  -p 7777:7777 \
  --env-file ../.env \
  -e DB_HOST=host.docker.internal \
  -e EMBEDDING_BACKEND=gms \
  secome-ai:latest
```
*   `--env-file ../.env` : 루트 `.env`(GMS_KEY, DB 정보 등)를 컨테이너에 주입.
*   `-e DB_HOST=...` : 컨테이너에서 본 DB 호스트로 덮어씀. (같은 compose 네트워크면 서비스명, 호스트 DB면 `host.docker.internal`)
*   `-e EMBEDDING_BACKEND=gms` : **컨테이너에서는 GMS 임베딩 권장.** 로컬 bge-m3 를 쓰려면 모델(~2.3GB)이 이미지에 포함돼야 하는데, `.dockerignore` 가 `model/` 을 제외하므로 별도 볼륨 마운트가 필요함:
    ```bash
    # 로컬 모델을 볼륨으로 마운트하는 경우 (호스트에 먼저 다운로드해 둘 것)
    docker run -d --name secome-ai -p 7777:7777 --env-file ../.env \
      -v "$(pwd)/model:/app/model" secome-ai:latest
    ```

### 6.2. 배포 확인
```bash
docker logs -f secome-ai          # 기동 로그
curl http://127.0.0.1:7777/health # {"status":"ok"}
```

### 6.3. 운영 배포 (docker-compose.prod.yml)

AI 서버는 `docker-compose.prod.yml` 의 `ai` 서비스로 편입되어 있습니다. Jenkins 의 `Deploy` 스테이지가
`docker compose -f docker-compose.prod.yml up -d --build` 로 함께 띄우고, `secome-ai` 가 `healthy` 가
되어야 배포를 성공으로 판정합니다.

| 항목 | 값 | 이유 |
| --- | --- | --- |
| 컨테이너명 | `secome-ai` | |
| 호스트 포트 | **열지 않음** | AI 서버에 인증이 없어 외부 노출 시 `memberId` 위장이 가능합니다 |
| 접근 경로 | `http://ai:7777` (compose 네트워크) | `secome-api` 만 호출합니다. Caddy 라우팅 대상이 아닙니다 |
| `DB_HOST` | `postgres` | compose 서비스명 |
| `EMBEDDING_BACKEND` | `gms` | 이미지에 torch 를 넣지 않습니다 |
| `ENABLE_TEST_UI` | `false` | 인증 없이 DB 를 들여다볼 수 있는 UI 라서 |
| DB 이미지 | `pgvector/pgvector:pg17` | `pgvector` 확장 필요. PG17 동일 메이저라 기존 볼륨 호환 |

`GMS_KEY` 는 Jenkins 크리덴셜 `secome-prod-env`(파일) 안의 `.env` 에 있어야 합니다. 없으면 compose 가
`GMS_KEY 가 필요하다` 로 배포를 즉시 실패시킵니다. (키가 비어 있으면 컨테이너는 정상 기동하고 `/health` 도
통과하는데 모든 LLM 호출만 502 로 실패해서, 배포가 성공한 것처럼 보이는 걸 막기 위함입니다.)

배포 후 확인 — 호스트에 포트가 없으므로 컨테이너 안에서 확인합니다.
```bash
docker logs -f secome-ai
docker exec secome-ai curl -fsS http://localhost:7777/health   # {"status":"ok"}
```

기동 로그에 `✅ pgvector 스키마 준비 완료` 가 찍히면 벡터 검색이 활성화된 상태입니다.
`⚠️ pgvector 미사용(키워드 검색 폴백)` 이 찍히면 확장 생성에 실패한 것이니 DB 이미지·권한을 확인하세요.