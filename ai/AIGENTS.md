# AI 백엔드 프로젝트 (AIGENTS) 개발 가이드라인

본 문서는 Secome AI 서버의 **실제 구현 기준** 규칙(Rules)과 구조 명세서입니다. AI 관련 코드를 작성하거나 수정할 때 아래 규칙을 준수하세요.

> 참고: 초기 계획서에는 자체 GPU 서버(Qwen2.5-7B 서빙, bge-m3 로컬 임베딩, ChromaDB/Milvus, 파인튜닝/양자화)가 있었으나,
> **현재는 로컬 GPU/파인튜닝 경로를 제거**하고 외부 GMS API(OpenAI 프록시) + PostgreSQL `pgvector` RAG로 단일화했습니다.

## 1. 아키텍처 (Architecture)

*   **AI 서버 (FastAPI, 이 리포지토리의 `ai/`):** 백엔드(Spring)로부터 요청을 받아 프롬프트를 조립하고 외부 LLM(GMS)을 호출하는 **경량 게이트웨이**.
    *   DB(PostgreSQL)를 `asyncpg`로 직접 조회해 RAG 컨텍스트를 만든다. (읽기 전용)
    *   **생성 결과(회의록/문서 갱신안 등)는 저장하지 않고 response(JSON)로 반환한다. 저장은 백엔드가 담당한다.**
*   **RAG:** PostgreSQL `pgvector` 확장을 사용. AI 서버가 소유하는 `document_embeddings` 테이블에 임베딩을 저장/검색한다.
    *   백엔드(JPA)가 관리하는 `documents` 테이블은 **변경하지 않는다.** (별도 임베딩 테이블만 AI가 관리)
    *   `pgvector`가 없거나 권한이 없으면 **키워드(ILIKE) 검색으로 자동 폴백**한다.

## 2. 기술 스택 (Tech Stack)

*   **언어/프레임워크:** Python 3.10+, FastAPI (async)
*   **DB 드라이버:** `asyncpg`
*   **외부 통신:** `httpx` (GMS API)
*   **RAG:** PostgreSQL + `pgvector` (별도 프레임워크 없이 SQL로 직접 구현)
*   **서버 포트:** `7777` (`uvicorn main:app --reload --port 7777`)

## 3. 사용 모델 및 역할 (Models)

| 구분 | 모델 | 역할 | 호출 규격 |
| --- | --- | --- | --- |
| Light | `gpt-4.1-nano` | 실시간 챗봇 Q&A(Function Calling), 식순 즉시 요약 | `system` 역할 + `max_tokens`/`temperature` 사용 |
| Heavy | `gpt-5` | 사전 회의록, 세션 요약, 최종 회의록, 문서 갱신안, 템플릿 추천 | `developer` 역할, `max_tokens`/`temperature` **미사용** |
| Embedding | `BAAI/bge-m3` (로컬, 1024차원) | 문서/질의 벡터화(RAG) | 로컬 로드 (`sentence-transformers`) |

임베딩은 기본적으로 **로컬 bge-m3**를 사용한다. `scripts/download_embedding_model.py`로 HuggingFace에서 받아
`ai/model/bge-m3`(git 미추적)에 저장하고, 서비스가 그 경로에서 로드한다.
`EMBEDDING_BACKEND=gms`로 두면 GMS의 `text-embedding-3-small`(1536차원)로 전환된다. (차원이 달라지므로
백엔드를 바꾸면 `document_embeddings` 테이블을 재생성해야 한다.) 모델명·차원·경로·URL은 `core/config.py`에서
환경변수로 오버라이드할 수 있다.

## 4. 코드 구조

```text
ai/
  ├ main.py                  # FastAPI 진입점 (lifespan에서 DB 풀/pgvector 스키마 준비)
  ├ requirements.txt
  ├ api/
  │   ├ urls.py              # 라우터 등록 (테스트 UI는 ENABLE_TEST_UI일 때만)
  │   └ views/
  │       ├ ai_views.py      # AI 엔드포인트
  │       └ home_views.py    # 테스트용 브라우저 UI (개발용)
  ├ core/
  │   ├ config.py            # 환경변수/모델/URL 설정
  │   └ database.py          # asyncpg 풀 + pgvector 스키마 준비(폴백 포함)
  ├ schemas/
  │   └ ai_schemas.py        # Pydantic DTO
  └ services/
      ├ ai_service.py        # 프롬프트 조립 + GMS(LLM) 호출 (nano/gpt-5)
      ├ db_queries.py        # DB 조회/인가 + 임베딩 SQL
      ├ embedding_service.py # GMS 임베딩 호출 + pgvector 직렬화
      └ rag_service.py       # 임베딩 동기화 + 의미 검색(+키워드 폴백)
```

## 5. 인가(Authorization) 규칙 — 반드시 준수

*   DB에 접근하는 모든 경로는 **요청자(member_id)의 프로젝트 멤버십을 강제 검증**한다. (`is_project_member`)
*   Function Calling 도구가 넘긴 `project_id`는 신뢰하지 않고 **세션의 project_id로 강제 치환**한다.
*   `memberId`/`projectId`는 요청 본문으로 들어오므로, **AI 서버는 반드시 백엔드 내부망에서만 호출**되어야 하고
    백엔드가 인증된 값(JWT 검증 결과)으로 채워 보내야 한다.

## 6. 통신 API 명세 (요약)

| 메서드/경로 | 모델 | 설명 |
| --- | --- | --- |
| `POST /api/ai/chat/completions` | nano | 실시간 RAG 챗봇 Q&A |
| `POST /api/ai/meetings/pre-generate` | gpt-5 | 사전 회의록 생성 |
| `POST /api/ai/meetings/section-summary` | nano | 식순 즉시 중간 요약 |
| `POST /api/ai/meetings/section-revision` | gpt-5 | 식순 요약 사후 교정 |
| `POST /api/ai/meetings/final-summary` | gpt-5 | 최종 회의록 생성 |
| `POST /api/ai/meetings/session-summary` | gpt-5 + RAG | 세션 종료 시 세션 요약 회의록 |
| `POST /api/ai/meetings/template-recommend` | gpt-5 + RAG | 사전 맞춤형 회의 템플릿 추천 |
| `POST /api/ai/meetings/finalize` | gpt-5 + RAG | 회의 종료: 최종 회의록 + 문서 갱신 제안(반환만) |

세부 요청/응답 필드는 `schemas/ai_schemas.py`를 기준으로 한다.
