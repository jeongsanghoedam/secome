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
pip install -r requirements.txt
```
> 임베딩까지 전부 GMS API 로 처리하므로 `torch` / `sentence-transformers` 같은 무거운 패키지가 없습니다.
> 설치는 수십 초면 끝나고, 로컬과 운영이 완전히 같은 의존성으로 돕니다.
> 별도로 받아야 할 모델 파일도 없습니다 — `.env` 의 `GMS_KEY` 만 있으면 됩니다.

### 1.3. DB / pgvector 준비
- RAG 의미 검색을 쓰려면 PostgreSQL 에 `pgvector` 확장이 필요합니다.
- Docker 로 띄운다면 `pgvector/pgvector:pg17` 이미지를 쓰면 확장이 포함되어 있습니다. (루트 `docker-compose.yml`)
- `pgvector` 가 없어도 서버는 뜨며, **키워드(ILIKE) 검색으로 자동 폴백**합니다.

### 1.4. 서버 실행
```bash
uvicorn main:app --reload --port 7777
```
*   **기본 포트:** `7777`
*   **Swagger 문서:** `http://127.0.0.1:7777/docs`
*   **헬스체크:** `http://127.0.0.1:7777/health`

## 2. 제공하는 핵심 API 명세

AI 서버는 백엔드(Spring Boot)와 연동됩니다. 모든 엔드포인트는 JSON으로 요청·응답하며, **생성 결과는 저장하지 않고 반환만 합니다.** (저장은 백엔드 담당)

엔드포인트는 **7개**이며 전부 `POST` 입니다.

| 경로 | 모델 | `memberId`/`projectId` | 역할 |
| --- | --- | --- | --- |
| `/ai/chat/completions` | gpt-4.1-mini | 필수 | 실시간 챗봇 Q&A (Function Calling, **의미 검색 + 문서 링크 인용**) |
| `/ai/meetings/session-transcribe` | whisper-1 | 불필요 | 세션 녹음(서명된 URL) → 구간 타임스탬프가 붙은 발화 배열 |
| `/ai/meetings/final-summary` | gpt-5 | **불필요** | 최종 회의록 생성 (`utterances` **하나만** 받는다. DB 미접근) |
| `/ai/documents/template-recommend` | gpt-5 | 불필요 | 프로젝트 개요·인터뷰 문답 기반 맞춤형 문서 템플릿 추천 |
| `/ai/documents/question-recommend` | gpt-4.1-mini | 불필요 | 기존 인터뷰 문답을 보고 새 인터뷰 질문 최대 5개 추천 |
| `/ai/documents/generate` | gpt-5 | 불필요 | 서류 1건 생성 (여러 건은 백엔드가 병렬 호출) |
| `/ai/documents/revision-document` | gpt-4.1-mini | 불필요 | 회의록 + 문서 제목 목록만 보고 고칠 문서를 추린다 (revision-suggest 앞단) |
| `/ai/documents/revision-suggest` | gpt-5 | 불필요 | 최종 회의록을 근거로 문서 1건을 고쳐 **전문**으로 돌려준다 |

`memberId` 가 필요한 엔드포인트는 내부에서 `project_member` 로 프로젝트 멤버십을 검증합니다. AI 서버에는 인증 필터가 없으므로 **백엔드가 인증 정보에서 채운 값만** 넣어야 합니다.

**DB 를 보는 것은 `chat/completions` 하나뿐입니다.** 나머지 여섯은 요청 본문만으로 완결되고 멤버십 검증도 없으니, 백엔드가 자기 엔드포인트에서 인증을 끝내고 불러야 합니다.

**벡터 RAG(`rag/retrieval.py`)를 쓰는 것도 챗봇 하나입니다.** `search_documents_semantic` 도구로 붙어 있습니다.

**요청·응답 필드 전체 명세는 [`docs/API.md`](docs/API.md)** 에 있습니다. 이 문서는 실행·배포 가이드입니다.

## 3. 전체 폴더 및 파일 구조 (기능별 패키지)

기능이 먼저, 레이어가 나중입니다. 엔드포인트 하나를 보려면 그 기능 폴더만 열면 됩니다.

```text
ai/
  ├ main.py                     # FastAPI 진입점. 기능별 router 등록
  ├ requirements.txt
  ├ Dockerfile
  ├ docs/                       # API 명세·설계 문서
  │
  ├ core/                       # 설정·DB (기능에 속하지 않는 것)
  │   ├ config.py               # 환경변수/모델/URL 설정
  │   └ database.py             # asyncpg 풀 + pgvector 스키마 준비(폴백 포함)
  │
  ├ llm/                        # GMS(외부 LLM) 호출 공용
  │   └ client.py               # gpt-5·whisper 호출 + JSON 파싱, 헤더/URL/타임아웃
  │
  ├ rag/                        # 검색·DB 조회 공용
  │   ├ chunking.py             # 문서를 절 단위 조각으로 자른다 (헤딩 기준)
  │   ├ embedding.py            # GMS 임베딩 호출 + pgvector 직렬화
  │   ├ retrieval.py            # 조각 동기화 + 의미 검색(+키워드 폴백) — 챗봇이 쓴다
  │   └ queries.py              # DB 조회/인가 + 조각 SQL
  │
  ├ chat/                       # /ai/chat/completions
  │   ├ router.py  schemas.py
  │   ├ service.py              # 도구 호출 루프 (mini)
  │   ├ tools.py                # Function Calling 도구 정의·실행
  │   └ prompts/system.py
  │
  ├ meetings/                   # /ai/meetings/{session-transcribe,final-summary}
  │   ├ router.py  schemas.py  service.py
  │   ├ transcribe.py           # 세션 녹음 STT (오디오 URL → 발화 배열). 프롬프트가 없어 service 와 분리
  │   └ prompts/                # base.py  final_summary.py
  │
  └ documents/                  # /ai/documents/{template-recommend,generate,revision-document,revision-suggest}
      ├ router.py  schemas.py  service.py
      ├ catalog.py              # 서류 카탈로그 14종 + 목차 15종 + 제목 정규화
      └ prompts/                # base.py  template_recommend.py  document_generate.py
                                #   revision_document.py  revision_suggest.py
```

기능 폴더 안은 `router.py`(HTTP) / `schemas.py`(DTO) / `service.py`(흐름) / `prompts/`(프롬프트 문구)로 나눕니다. 새 엔드포인트는 맞는 기능 폴더에 넣고, 없으면 새 폴더를 만듭니다.

## 4. RAG(pgvector) 동작 방식

챗봇의 `search_documents_semantic` 도구가 이 경로를 탄다.

*   AI 서버가 소유하는 `document_chunks` 테이블에 **문서 조각**을 저장한다. (백엔드의 `documents` 는 건드리지 않음)
*   문서 1건 = 조각 N건이다. 마크다운 헤딩 기준으로 자르고, 40자 미만 절은 다음 절에 붙이고, 1,500자를 넘으면 문단 단위로 더 나눈다 (`rag/chunking.py`).
*   검색 시 새로 추가/변경된 문서만 자동으로 다시 자르고 임베딩한다(lazy sync). 안 바뀐 문서는 GMS 호출 0건.
*   관련도 컷라인(`RAG_MAX_DISTANCE` / `RAG_RELATIVE_WINDOW`)은 구조만 들어가 있고 기본값이 무필터다. 실데이터가 쌓이면 `dev/rag_distances.py` 로 거리 분포를 보고 좁힌다.
*   `pgvector` 확장이 없거나 권한이 부족하면 키워드(ILIKE) 검색으로 자동 폴백한다.
*   임베딩은 GMS API(`text-embedding-3-small`, **1536차원**)로 생성한다. 로컬에 받아둘 모델은 없다.
    *   `GMS_KEY` 가 없거나 틀리면 임베딩 호출이 502 로 실패하는데, `retrieve_context` 가 이를 잡아 **키워드 검색으로 조용히 폴백**한다. 응답은 200 이므로 로그를 봐야 알 수 있다.
    *   모델을 바꿔 차원이 달라지면 `EMBEDDING_DIM` 과 함께 `document_chunks` 를 재생성해야 한다.
*   DB 에 접근하는 모든 경로는 `is_project_member` 로 요청자의 프로젝트 멤버십을 먼저 검증한다.
*   답변에는 근거가 `[문서 제목](projects/{projectId}/documents/{documentId})` 마크다운 링크로 박혀 나온다. 모델은 `[1]` 같은 번호만 쓰고, 링크 치환은 `chat/service.py` 의 `link_citations()` 가 한다 — **LLM 에게 UUID 를 뱉게 하지 않는다.** 틀린다.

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

### 5.3. 실시간 챗봇 (의미 검색) — curl 예시
```bash
curl -X POST http://127.0.0.1:7777/ai/chat/completions \
  -H "Content-Type: application/json" \
  -d '{
    "userPrompt": "우리 로그인 정책이 어떻게 돼 있어?",
    "memberId": 1,
    "projectId": 1
  }'
# → {"summary": "..."}
```
> `memberId`/`projectId` 는 실제 DB 에 존재하고 멤버십이 있어야 문서 조회가 됩니다.
> (없으면 권한 없음으로 안내됩니다.)

### 5.4. 회의 요약 (gpt-5) — curl 예시
```bash
curl -X POST http://127.0.0.1:7777/ai/meetings/final-summary \
  -H "Content-Type: application/json" \
  --max-time 200 \
  -d '{
    "utterances": [
      {"startSeconds": 0.0, "endSeconds": 4.24, "text": "오늘은 로그인 방식을 정하겠습니다."},
      {"startSeconds": 4.24, "endSeconds": 6.8, "text": "구글 로그인으로 단일화하죠."}
    ]
  }'
# → {"finalSummary": "# 로그인 방식 확정 회의록 ..."}
```
> **필드는 `utterances` 하나뿐이고, 필수이며 최소 1건이어야 합니다.** 누락(`{}`)과 빈 배열(`[]`) 모두 `422` 입니다.
> `memberId`/`projectId`/`meetingTitle` 은 받지 않습니다 —
> DB 를 보지 않으므로 멤버십 검증이 없고, 회의 제목은 모델이 대화에서 파악해 직접 씁니다.
> 원소는 **`Utterance`**(`startSeconds`/`endSeconds`/`text`)이고 필드 이름까지 같아서, `session-transcribe` 응답을 **그대로** 넣으면 됩니다.
> `gpt-5` 는 20초~2분이 걸리므로 `--max-time` 을 넉넉히 주세요.

각 엔드포인트의 요청/응답 필드는 **[`docs/API.md`](docs/API.md)** 에 전부 정리돼 있습니다. 코드로 확인하려면 해당 기능 폴더의 `schemas.py` 또는 Swagger `/docs` 를 보세요.

## 6. 배포 (Docker)

### 6.1. 이미지 빌드 & 단독 실행

> **로컬 전용입니다. 운영 EC2 에서는 실행하지 마세요.** `secome-ai:latest` 는
> `docker-compose.prod.yml` 이 `secome-ai` 컨테이너를 만들 때 해석하는 이름입니다.
> 운영 호스트에서 이 명령을 돌리면 이름표가 이 빌드로 옮겨가고, 다음에 그 이름이
> 해석될 때(예: `--build` 없는 `compose up -d`) 운영에 그대로 올라갑니다.
> 운영에서 확인만 할 거라면 6.2 를 보세요.

```bash
cd ai
docker build -t secome-ai:latest .

docker run -d --name secome-ai \
  -p 7777:7777 \
  --env-file ../.env \
  -e DB_HOST=host.docker.internal \
  secome-ai:latest
```
*   `--env-file ../.env` : 루트 `.env`(GMS_KEY, DB 정보 등)를 컨테이너에 주입.
*   `-e DB_HOST=...` : 컨테이너에서 본 DB 호스트로 덮어씀. (같은 compose 네트워크면 서비스명, 호스트 DB면 `host.docker.internal`)
*   마운트할 모델 볼륨은 없습니다. 임베딩이 전부 GMS API 라 이미지가 그대로 완결됩니다.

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
| `EMBEDDING_DIM` | `1536` | `text-embedding-3-small` 의 차원. 크리덴셜 `.env` 에 옛 값(1024)이 남아 있어도 덮어쓰기 위함 |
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

### 6.4. 개발 배포 (docker-compose.dev.yml)

`develop` 브랜치는 **prod 와 완전히 분리된 dev 스택**으로 나갑니다. Jenkins 의 `Deploy Dev` 스테이지가
`docker compose -p secome-dev -f docker-compose.dev.yml` 로 띄웁니다. project name·컨테이너명·포트·볼륨이
전부 달라서 같은 EC2 안에서 prod 를 건드리지 않습니다.

| 항목 | dev | prod |
| --- | --- | --- |
| 컨테이너명 | `secome-ai-dev` | `secome-ai` |
| DB 컨테이너 · 볼륨 | `secome-postgres-dev` · `postgres-data-dev` | `secome-postgres` · `postgres-data` |
| 호스트 포트 | `127.0.0.1:17777` (SSH 터널 전용) | 열지 않음 |
| `GMS_SUMMARY_MODEL` | `gpt-5-nano` | `gpt-5` |
| Jenkins 크리덴셜 | `secome-dev-env` | `secome-prod-env` |

**두 스택은 DB 를 공유하지 않습니다.** 양쪽 `DB_HOST` 가 똑같이 `postgres` 로 적혀 있지만, compose
project name 이 달라 각자의 네트워크에서 자기 스택 DB 로 해석됩니다. dev 데이터는 prod 에 영향이 없고,
반대로 dev 에는 prod 데이터가 없습니다.

요약 모델만 다르게 둡니다 — dev 는 품질보다 토큰 단가가 중요해서 `gpt-5-nano` 를 씁니다. 챗봇(`gpt-4.1-mini`),
임베딩(`text-embedding-3-small`), STT(`whisper-1`) 는 양쪽 같습니다.

dev 는 `127.0.0.1:17777` 이 열려 있어 SSH 터널로 Swagger 를 볼 수 있습니다.
```bash
ssh -L 17777:127.0.0.1:17777 ubuntu@i15e105.p.ssafy.io
# 이후 로컬 브라우저에서 http://127.0.0.1:17777/docs
```
