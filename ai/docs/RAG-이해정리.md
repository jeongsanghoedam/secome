# Secome AI 서버 — RAG 동작 이해 정리

> 대화 중 나눈 개념 설명을 주제별로 정리한 문서입니다. (임베딩/RAG 흐름 이해용)

---

## 1. `rag_service.py` — "관련 서류를 찾아주는" 담당

AI가 관련 문서를 찾아 LLM이 답변하는 흐름에서, **앞의 '문서 찾기'** 를 담당하는 파일. 함수 3개로 구성.

### ① `sync_project_embeddings` — 문서 벡터 최신화
- `documents` 테이블에서 **임베딩이 없거나 수정된 문서만** 골라옴
- 그 문서들만 임베딩 → `document_embeddings` 테이블에 저장(upsert)
- 안 바뀐 문서는 건너뜀 → **바뀐 게 없으면 임베딩 호출 0회** (효율 포인트)

### ② `retrieve_context` — 메인 함수 (검색)
사용자 질문 → 관련 문서 조각 리스트 반환. 순서:
1. **인가 검증**: 요청자가 이 프로젝트 멤버인지 확인, 아니면 `AuthorizationError`
2. **의미 검색**(pgvector 있을 때): 문서 벡터 최신화 → 질문 임베딩 → 코사인 거리로 top_k 문서
3. **폴백**: pgvector가 없거나 검색 실패 시 → 키워드(ILIKE) 검색으로 대체 (서비스 안 죽음)

### ③ `format_context` — 프롬프트용 포장
찾은 문서들을 `[문서 i] (카테고리) 제목 + 본문` 형태의 문자열로 합침(문서당 2000자 제한).

### 누가 쓰나
`ai_service.py`의 gpt-5 기능들이 사용:
```python
chunks = await rag_service.retrieve_context(질문, projectId, memberId)  # 서류 찾기
rag_context = rag_service.format_context(chunks)                        # 프롬프트용 포장
# → gpt-5 프롬프트에 [참고 문서]로 삽입 → 답변 생성
```
**정리: `rag_service` = 서류 찾기 담당 / `ai_service` = LLM 호출(답변 생성) 담당**

---

## 2. 임베딩은 GMS로 하나? → 그렇다 (로컬 bge-m3는 도입했다가 철회)

한때 **로컬 `BAAI/bge-m3`(1024차원)** 로 전환했다가, 배포를 준비하면서 **GMS 임베딩으로 되돌렸다.**

| 용도 | 모델 | 방식 |
|---|---|---|
| 실시간 챗봇 | gpt-4.1-nano | GMS `/v1/chat/completions` |
| 회의 요약류 | gpt-5 | GMS `/v1/chat/completions` |
| **RAG 임베딩** | **text-embedding-3-small (1536차원)** | GMS `/v1/embeddings` |

**철회 이유:**
- **메모리**: bge-m3(568M 파라미터)는 RAM에 약 2.3GB를 상주한다. 운영 EC2 한 대에 Jenkins(JVM)/Spring(JVM)/Node/Postgres가 이미 올라가 있어 OOM이 난다.
- **속도**: GPU가 없어 CPU 추론이다. GMS API 왕복(수백 ms)보다 오히려 느리다.
- **이미지 크기**: `torch`가 리눅스에서 CUDA 패키지까지 끌고 와 이미지가 200MB → 5GB로 불어난다.
- **비용 이점 없음**: GMS는 SSAFY가 제공해 임베딩 호출이 공짜다.

관련 코드(`_get_local_model` / `_embed_texts_local`), `scripts/download_embedding_model.py`,
`requirements-local.txt`, `EMBEDDING_BACKEND` 스위치는 모두 제거했다. 지금은 분기 없이 GMS 경로 하나뿐이다.

---

## 3. PostgreSQL에 임베딩이 언제/어떻게 저장되나?

**핵심: 백엔드가 데이터를 저장할 때는 임베딩이 안 된다. AI 서버가 나중에 따로 만든다.**

```
[백엔드(Spring)]  documents 테이블에 원문(text)만 저장  ❌ 벡터 없음
        │  (나중에, AI가 RAG 검색할 때)
        ▼
[AI 서버]  document_embeddings 테이블에 벡터 저장  ← AI 전용 별도 테이블
```

| 테이블 | 소유 | 내용 |
|---|---|---|
| `documents` | 백엔드(JPA) | 문서 원문(text). 임베딩 없음 |
| `document_embeddings` | **AI 서버** | 벡터(1536), source_updated_at 등 |

### 임베딩이 만들어지는 시점 (lazy 방식)
RAG 검색이 필요한 순간, `sync_project_embeddings`가:
- 새 문서(임베딩 없음) → 임베딩 생성
- 수정된 문서(`updated_at` 증가) → 재임베딩
- 안 바뀐 문서 → 기존 벡터 재사용

**왜 별도 테이블?** `documents`는 백엔드가 관리해서 AI가 컬럼을 추가하면 충돌 위험 → AI가 자기 테이블을 따로 둠.

---

## 4. 전체 RAG 흐름 (요청 1건 처리)

```
사용자 인풋(질문) 도착
   │
   ▼
① 인가 확인: 이 사람 이 프로젝트 멤버 맞아?  (project_member 조회)
   │
   ▼
② 문서 임베딩 동기화: 새/수정된 문서만 임베딩 → document_embeddings 저장
   (바뀐 게 없으면 아무것도 안 함)
   │
   ▼
③ 질문 임베딩: 사용자 질문을 벡터로 변환 (저장 안 하고 그때만 사용)
   │
   ▼
④ 벡터 검색: document_embeddings에서 질문 벡터와 가장 가까운 top_k 문서
   │
   ▼
⑤ 찾은 문서 원문을 프롬프트에 넣어 gpt-5에게 답변/요약 요청
```

| 단계 | 대상 | 테이블 | 임베딩? |
|---|---|---|---|
| ② 문서 동기화 | 새/바뀐 문서 | `documents`(읽기)→`document_embeddings`(쓰기) | ✅ 문서 임베딩 |
| ③ 질문 임베딩 | 사용자 인풋 | (DB 아님) | ✅ 질문 임베딩 |
| ④ 벡터 검색 | 질문 벡터 | `document_embeddings`(읽기) | ❌ 기존 벡터끼리 비교 |

**문서 벡터는 저장해두고 재사용, 질문 벡터는 매번 계산 후 버림**(질문은 매번 다르므로).

---

## 5. API Response 양식

확인 방법: **Swagger UI** `http://127.0.0.1:7777/docs` / 요청형식 `schemas/ai_schemas.py` / 응답형식 `services/ai_service.py`의 return.

| 엔드포인트 | Response JSON |
|---|---|
| `POST /ai/chat/completions` | `{ "summary": "..." }` |
| `POST /ai/documents/pre-generate` | `{ "documents": [{ "index": 0, "title": "...", "content": "..." }], "failedIndexes": [] }` |
| `POST /ai/meetings/section-summary` | `{ "summary": "..." }` |
| `POST /ai/meetings/section-revision` | `{ "revisedSummary": "..." }` |
| `POST /ai/meetings/final-summary` | `{ "finalSummary": "..." }` |
| `POST /ai/meetings/session-summary` | `{ "sessionSummary": "..." }` |
| `POST /ai/meetings/template-recommend` | `{ "recommendedTemplate": "..." }` |
| `POST /ai/meetings/finalize` | `{ "meetingTitle": "...", "result": "...", "referencedDocuments": [{"title","category"}] }` |

### 예시 — 챗봇 (RAG)
요청:
```json
POST /ai/chat/completions
{ "userPrompt": "우리 로그인 정책이 어떻게 돼 있어?", "memberId": 1, "projectId": 1, "context": "", "outputFormat": "chat" }
```
응답:
```json
{ "summary": "요구사항 문서에 따르면 회원 인증은 구글 소셜 로그인(Google OAuth 2.0)으로 단일화되어 있고..." }
```

### 예시 — finalize
```json
{
  "meetingTitle": "인증 방식 확정 회의",
  "result": "## 최종 회의록\n...\n\n## 문서 갱신 제안\n...",
  "referencedDocuments": [
    { "title": "로그인 요구사항 명세", "category": "REQUIREMENT" },
    { "title": "회의 API 명세", "category": "API_SPEC" }
  ]
}
```

> 참고: 현재 응답 스키마가 코드에 정식 선언된 건 챗봇(`ChatCompletionResponse`) 하나뿐. 나머지는 dict로 반환하므로 Swagger에 구체 필드가 안 뜸. 필요하면 각 엔드포인트에 Response 모델을 추가할 수 있음.

---

## 6. 실행 / 테스트 / 배포 요약

- **실행**: `.env` 세팅(`GMS_KEY` 필수) → venv+`pip install -r requirements.txt` → `uvicorn main:app --reload --port 7777`
  - 받아둘 모델이 없어서 별도 준비 단계가 없다.
- **테스트**: `/health` 확인 → Swagger `/docs`에서 Try it out, 또는 curl로 `/ai/chat/completions` 호출
- **배포(Docker)**: `docker build -t secome-ai .` → `docker run -p 7777:7777 --env-file ../.env ...`
  - 마운트할 모델 볼륨 없음. 이미지가 그대로 완결된다.
  - `Dockerfile`은 `uvicorn` 직접 실행으로 수정됨 (이전의 start.sh/Ollama 참조 제거)
  - `docker-compose.prod.yml`에 `ai` 서비스로 편입 완료 (Jenkins `Deploy` 가 함께 띄우고 healthy 판정)

자세한 내용은 `readme.md` 5·6장 참고.

## 7. 임베딩 성능

- **text-embedding-3-small (GMS, 1536차원)** — 네트워크 왕복 수백 ms. 로컬 상주 모델 없음.
- RAG에서 요청당 임베딩은 **질문 1건**뿐(문서는 lazy sync). 그마저도 **gpt-5(수 초~수십 초)가 병목**이라 체감 영향 작음.
- **실시간 챗봇(nano)은 벡터 임베딩을 안 씀**(Function Calling 키워드 검색) → 빠른 경로엔 임베딩 호출 자체가 없음.
- 병목은 임베딩이 아니라 **첫 RAG 호출의 문서 일괄 임베딩**이다. 문서가 많으면 httpx 타임아웃(60초)에 걸릴 수 있다.

## 8. 임베딩 생명주기 & CRUD

재임베딩이 필요한 건 **내용이 바뀌는 C·U뿐**. R은 불필요, D는 "재임베딩"이 아니라 "임베딩 삭제".

| 연산 | 임베딩 처리 | 현재 코드 |
|---|---|---|
| **C**reate | 새로 임베딩 | ✅ 자동 (임베딩 row 없음 → stale) |
| **R**ead | 불필요 | — |
| **U**pdate | 재임베딩 | ✅ 자동 (`updated_at` 증가 → stale) |
| **D**elete | 임베딩 삭제 | ⚠️ 미처리 (고아 row 남음) |

- 재임베딩은 **바뀐 문서 1건만**, **lazy**(다음 검색 때), 내용 변경 시에만 → "계속 다시 임베딩"이 아님.
- 백엔드 JPA `BaseEntity(@LastModifiedDate)`가 `updated_at`을 자동 갱신 → AI가 연동 없이 변경 감지.
- **D 고아 문제**: 문서 삭제 시 `document_embeddings`에 벡터가 남음. 단 `vector_search`가 `documents`와 INNER JOIN이라 **검색 결과엔 안 나옴(정확성 문제 없음)**, 용량만 쌓임. 정리하려면 sync 시 prune 또는 백엔드 삭제 알림.

## 9. 두 테이블은 FK로 연결해야 하나? (설계 결정)

- `documents`와 `document_embeddings`는 **같은 DB의 다른 테이블**(별도 DB 아님) → FK 기술적으로 가능.
- **FK(`ON DELETE CASCADE`) 장점**: D 고아 문제 자동 해결 + 무결성 보장.
- **FK를 안 쓴 이유**:
  1. 소유권 — `documents`는 백엔드 Hibernate(`ddl-auto`)가 관리. AI가 그 테이블에 제약을 얹으면 결합↑
  2. 기동 순서 — FK 걸려면 `documents`가 먼저 존재해야 함(실제로 DB가 빈 상태였음). AI 독립 기동이 깨짐
  3. 서비스 경계 — 독립 배포 서비스끼리 DB FK 결합은 지양
- **현재 선택**: 하드 FK 없이 **논리적 참조**(document_id에 UUID 저장) + 앱 로직으로 무결성 처리. AI 기동 독립성 우선.
- 대안(B): "같은 DB 1개 + 백엔드가 항상 먼저 마이그레이션" 전제를 확정할 수 있으면 FK+CASCADE가 정공법.

## 10. 백엔드 저장 시 임베딩? → AI가 추적 (Pull/Lazy)

- **백엔드에 임베딩 로직 불필요.** 백엔드는 `documents`에 string만 저장하면 됨(`updated_at`은 JPA `@LastModifiedDate`가 자동 기록).
- AI가 검색할 때 `sync_project_embeddings`로 "임베딩 없거나 `updated_at` 바뀐 문서"를 스스로 찾아 따라잡음.

| | Pull/Lazy (현재) | Push/Eager (대안) |
|---|---|---|
| 트리거 | AI가 검색 시 스스로 | 백엔드가 저장 후 AI에 알림 호출 |
| 백엔드 작업 | 없음 | 문서 CUD 시 AI 호출 코드 추가 |
| 첫 검색 속도 | 첫 검색 때 임베딩하느라 살짝 느림 | 미리 돼 있어 빠름 |
| 삭제 정합성 | 고아 남음 | 즉시 반영 가능 |
| 결합도 | 낮음(독립) | 높음 |

- Push로 갈 경우 백엔드는 "임베딩"이 아니라 **"문서 바뀜" 알림**만 보냄(`POST /documents/{id}/embed`, `DELETE .../embedding`). 실제 임베딩은 여전히 AI가 함.
- **현재 규모엔 Pull 권장.** 실시간성/삭제 정합성이 중요해지면 Push 전환.

## 11. 배포(Jenkins) 현황 — ✅ AI 서버 자동 배포 편입 완료

| 질문 | 답 | 이유 |
|---|---|---|
| develop 머지로 Jenkins가 AI 켜나? | ❌ | Deploy 스테이지가 `when { branch 'main' }` — main에서만 배포. develop에서는 이미지 빌드까지만 |
| main에 가면 켜지나? | ✅ | `docker-compose.prod.yml`에 `ai` 서비스 편입됨 |
| CI가 AI를 빌드/검증하나? | ✅ | `AI Build` 스테이지가 모든 브랜치에서 `docker build ./ai` 수행 |

- 배포 명령: `docker compose -p secome -f docker-compose.prod.yml up -d --build --remove-orphans`
- `--remove-orphans` 때문에 **수동으로 띄운 AI 컨테이너가 있으면 배포 때 지워진다.**
- 헬스체크는 `secome-api` / `secome-web` / `secome-ai` 셋 다 `healthy` 여야 성공 판정.

### 적용된 내용
1. `docker-compose.prod.yml`에 `ai` 서비스 추가 — `build: ./ai`, `env_file: .env`, `DB_HOST: postgres`, `EMBEDDING_DIM: "1536"`, `ENABLE_TEST_UI: "false"`, `/health` 헬스체크. **`ports`는 열지 않는다**(인증이 없어 외부 노출 시 `memberId` 위장 가능)
2. prod의 postgres 이미지를 `pgvector/pgvector:pg17`로 교체 (같은 PG17이라 기존 볼륨 호환)
3. Jenkinsfile에 `AI Build` 스테이지 추가 + 헬스체크 판정에 `secome-ai` 포함

> ⚠️ **`GMS_KEY`가 Jenkins 크리덴셜 `secome-prod-env`에 들어있어야 한다.** compose에 `${GMS_KEY:?}` 가드가 걸려 있어, 없으면 `docker compose up`이 시작조차 못 하고 배포 전체가 실패한다.

> ⚠️ **AI 헬스체크는 거짓 성공을 낸다.** `/health`가 정적 응답이고 `main.py`의 lifespan이 DB 연결 실패를 삼키기 때문에, DB를 못 붙어도 `GMS_KEY`가 틀려도 `healthy`가 된다. 배포 후 `docker logs secome-ai`로 직접 확인할 것.

---

## 요약 한 줄
사용자는 **프롬프트만** 주면, AI 서버가 **관련 문서를 벡터 검색(RAG)** 으로 찾아 **LLM(gpt-5/nano)** 이 그 문서를 근거로 답변한다. 문서 임베딩은 AI 전용 `document_embeddings` 테이블에 lazy 방식으로 저장·재사용된다.
