# Secome AI 서버 API 명세

백엔드(Spring Boot) · 프론트엔드(Next.js) 연동용 문서. **현재 `ai/` 에 구현된 코드 기준**이며, 구현되지 않은 것은 [8. 아직 없는 것](#8-아직-없는-것) 에 따로 적었다.

- **백엔드 담당자** → 1(인증 규약) · 3(타입) · 4(엔드포인트) · 5(호출 순서·데이터 출처) · 6.2(예시 코드) · 8
- **프론트 담당자** → 2(응답 시간) · 6.3(예시 코드) · 7(오류) · 4.1(챗봇 제약)

| 절 | 내용 |
| --- | --- |
| [1](#1-연결-정보) | 연결 정보 · 인증 규약 · **임베딩 동기화(테이블 소유권)** |
| [2](#2-엔드포인트-요약) | 엔드포인트 요약표 |
| [3](#3-공통-타입) | 공통 타입 (`TranscriptInput` · `Utterance`) |
| [4](#4-엔드포인트-상세) | 엔드포인트 7개 상세 |
| [5](#5-회의-라이프사이클--언제-무엇을-부르나) | 회의 라이프사이클 · 백엔드 데이터 출처 매핑 |
| [6](#6-요청-방법) | 요청 방법 (curl · Spring · Next.js) |
| [7](#7-오류-응답) | 오류 응답 |
| [8](#8-아직-없는-것) | 아직 없는 것 (연동 전 할 일) |
| [9](#9-연동하면서-같이-정리할-백엔드-이슈) | 같이 정리할 백엔드 이슈 |

---

## 1. 연결 정보

| 항목 | 값 |
| --- | --- |
| Base URL (로컬) | `http://localhost:7777` |
| Base URL (운영·컨테이너) | `http://ai:7777` — compose **서비스명** `ai`. `app` 서비스에 `AI_BASE_URL` 로 주입돼 있다 |
| Content-Type | `application/json` (요청·응답 모두) |
| 인증 | **없음** — 아래 "인증 규약" 참고 |
| Swagger | `GET /docs` |
| 헬스체크 | `GET /health` → `{"status":"ok"}` |

### 1.1 인증 규약 (중요)

AI 서버에는 인증 필터가 없다. 요청자를 식별하는 `memberId` 를 **요청 본문으로 받는다**.

- **프론트엔드는 AI 서버를 직접 호출하지 않는다.** 반드시 백엔드를 경유한다.
- **백엔드가 `memberId` 를 채운다.** `@AuthenticationPrincipal Long memberId` 로 받은 값을 쓰고, 클라이언트가 보낸 `memberId` 는 절대 신뢰하지 않는다.
- AI 서버 포트(7777)는 외부에 열지 않는다. (열면 아무나 남의 `memberId` 로 위장 가능)

`memberId` 가 들어가는 엔드포인트는 내부에서 `project_member` 테이블로 프로젝트 멤버십을 검증한다. 멤버가 아니면 데이터를 돌려주지 않는다.

### 1.2 공통 규약

- **AI 서버는 생성 결과를 저장하지 않는다.** 회의록·요약 본문은 만들어서 반환만 하고, 저장은 백엔드 담당. 단 **검색용 임베딩은 AI 서버가 소유하고 저장한다** — [1.3 임베딩 동기화](#13-임베딩-동기화-백엔드가-할-일-없음) 참고.
- 응답 본문의 생성 결과는 **마크다운 문자열**이다. (챗봇 포함)
- 스트리밍(SSE) 미지원. 요청-응답 1회.
- **타임아웃**: AI 서버 내부적으로 `gpt-4.1-mini` 60초, `gpt-5` 180초를 기다린다. 백엔드 HTTP 클라이언트 타임아웃은 **200초 이상**으로 잡아야 한다. (기본값 그대로 두면 백엔드가 먼저 끊는다)

### 1.3 임베딩 동기화 (백엔드가 할 일 없음)

> **이 흐름을 타는 것은 챗봇(`chat/completions`)의 `search_documents_semantic` 도구다.** 백엔드가 따로 부를 일은 없다.

RAG 검색을 위해 문서를 벡터로 바꿔 저장하는 일은 **AI 서버가 스스로 한다.** 백엔드는 임베딩 API를 호출할 필요가 없다.

**테이블 소유권**

| 테이블 | 백엔드 | AI 서버 |
| --- | --- | --- |
| `documents`, `meeting`, `meeting_session`, `project`, `project_member` | 읽기·쓰기 | **읽기만** |
| `document_chunks` | 안 건드림 | 만들고 읽고 쓴다 |

`document_chunks` 테이블과 `pgvector` 확장은 AI 서버가 기동할 때 자동 생성한다. 마이그레이션 파일이 따로 없다. `documents` 로 향하는 FK 는 걸지 않는다 — 백엔드 스키마에 의존성을 만들지 않기 위함이다.

**문서 1건이 조각 N건으로 들어간다.** 마크다운 헤딩(`##`) 기준으로 자르고, 40자 미만인 절은 다음 절에 붙이고, 1,500자를 넘으면 문단 단위로 더 나눈다 (`rag/chunking.py`). 절 단위라 검색 결과가 "어느 문서의 어느 절" 까지 특정된다.

**동작 순서**

1. 백엔드가 회의록을 `documents` 에 저장한다. (`POST /projects/{projectId}/documents`, `category: "MEETING_NOTE"`)
2. 이 시점에는 아직 임베딩이 없다. **AI 서버에 알릴 필요 없다.**
3. 이후 챗봇이 의미 검색을 하면, 검색 직전에 해당 프로젝트의 문서 중 **조각이 없거나 `updated_at` 이 바뀐 것만** 골라 다시 자르고 임베딩한다. 조각 교체는 그 문서 것을 전부 지우고 다시 넣는다(한 트랜잭션).
4. 그다음 벡터 검색을 수행한다.

즉 **저장 → 다음 RAG 호출 시 자동 반영(lazy sync)** 이다. 문서를 수정해도 `updated_at` 이 갱신되므로 다음 호출에서 자동으로 다시 임베딩된다. 변경분이 없으면 임베딩 호출이 0건이라 반복 호출 비용은 없다.

`pgvector` 확장이 없거나 권한이 부족하면 임베딩 단계를 건너뛰고 **키워드(ILIKE) 검색으로 자동 폴백**한다. 서버는 정상 기동하고 RAG 엔드포인트도 응답하지만, 검색 품질이 떨어진다. 기동 로그에서 `pgvector 스키마 준비 완료` 가 찍히는지 확인할 것.

> **주의 — 첫 호출이 느리다**
> 새 문서가 많이 쌓인 뒤의 **첫 의미 검색**은 그 문서들을 전부 자르고 임베딩할 때까지 기다린다. 대화 중이라 이 지연이 특히 아프다. 대량 문서를 한 번에 넣는 상황(초기 데이터 이관 등)이라면, 사용자 요청이 아닌 시점에 챗봇을 한 번 호출해 미리 채워두는 편이 안전하다.

> **한계 — 문단 하나가 1,500자를 넘으면 안 쪼갠다**
> 한국어 문장 분리가 필요해 비용이 큰데 마크다운 문서에서 그런 문단은 드물다. 초과 조각이 자주 보이면 그때 넣는다. (`rag/chunking.py` 의 `ponytail:` 주석)

> **문서 삭제** — `documents` 에서 문서를 지우면 `document_chunks` 에 행이 남는다. 검색 쿼리가 `documents` 와 조인하므로 **검색 결과에 나오지는 않지만**(실측 확인), 쓰이지 않는 행이 쌓인다. 삭제 기능을 만들 때 정리 로직을 함께 넣으면 좋다.

---

## 2. 엔드포인트 요약

| 경로 (`POST`) | 모델 | 검색 | `memberId`/`projectId` | 용도 |
| --- | --- | --- | --- | --- |
| `/ai/chat/completions` | gpt-4.1-mini | **의미(벡터) + 키워드** | **필수** | 실시간 챗봇 Q&A. 답변에 **문서 링크**를 박아 준다 |
| `/ai/meetings/final-summary` | gpt-5 | 없음 | **불필요** | 최종 회의록 생성 (**`utterances` 하나만** 받는다. DB 미접근) |
| `/ai/documents/template-recommend` | gpt-5 | 없음 | 불필요 | 맞춤형 문서 템플릿 추천 |
| `/ai/documents/question-recommend` | gpt-4.1-mini | 없음 | 불필요 | 기존 인터뷰 문답을 보고 새 인터뷰 질문을 최대 5개 추천 |
| `/ai/documents/generate` | gpt-5 | 없음 | 불필요 | 서류 1건 생성 (여러 건은 백엔드가 병렬 호출) |
| `/ai/documents/revision-document` | gpt-4.1-mini | 없음 | 불필요 | 회의록 + 문서 **제목 목록**만 보고 고칠 문서를 추린다 (아래 revision-suggest 앞단) |
| `/ai/documents/revision-suggest` | gpt-5 | 없음 | 불필요 | 최종 회의록을 근거로 문서 1건을 고쳐 **전문**으로 돌려준다 |
| `/ai/meetings/session-transcribe` | whisper-1 | 없음 | 불필요 | 세션 녹음(서명된 URL) → 구간 타임스탬프가 붙은 발화 배열 |
| `/ai/projects/timeline-entry` | gpt-5 | 없음 | 불필요 | 한 주치 회의록·문서 변경 + 직전 구간 항목 → 연혁 항목 1건 (요약·미결·제안·채점) |

> **응답 시간 감각** — `gpt-4.1-mini` 는 보통 1~5초, `gpt-5` 는 **20초~2분**이 걸린다. gpt-5 계열은 프론트에서 동기 대기하게 만들면 안 된다. (로딩 상태 + 백그라운드 처리 필요)

> **표의 `gpt-5` 는 기본값이다.** 요약/문서 생성 모델은 `GMS_SUMMARY_MODEL` 로 바꿀 수 있다
> (`gpt-5` / `gpt-5-mini` / `gpt-5-nano` — 요청·응답 형식은 동일). 개발·테스트 환경에서
> `gpt-5-nano` 로 두면 토큰 비용이 줄고 응답도 다소 빨라진다. [부록 · 환경 변수](#부록--환경-변수) 참고.

---

## 3. 공통 타입

여러 엔드포인트에서 재사용되는 객체.

```json
{
  "speaker": "김철수",
  "content": "구글 로그인으로 단일화하죠.",
  "spokenAt": "10:05"
}
```

**`TranscriptInput`** — STT 발화 1건.

| 필드 | 타입 | 필수 | 비고 |
| --- | --- | --- | --- |
| `speaker` | string | O | 화자 이름 (ID 아님, 사람이 읽는 이름) |
| `content` | string | O | 발화 내용 |
| `spokenAt` | string | O | **자유 형식 문자열.** 서버가 파싱하지 않고 프롬프트에 그대로 넣는다. `"10:05"` 도 ISO-8601 도 된다. 팀에서 하나로 통일할 것 |

> **지금 `TranscriptInput` 을 받는 엔드포인트는 없다.** `revision-suggest` 가 마지막 사용처였는데 `meetingNote` 기반으로 바뀌면서 STT 를 받지 않게 됐다. 타입 정의는 화자가 있는 STT 를 다시 쓸 때를 위해 남겨 뒀다.

```json
{ "startSeconds": 0.0, "endSeconds": 4.24, "text": "안녕하세요, 오늘 회의를 시작하겠습니다." }
```

**`Utterance`** — 녹음 구간 1건. **화자가 없다.**

| 필드 | 타입 | 필수 | 비고 |
| --- | --- | --- | --- |
| `startSeconds` | number | O | 녹음 시작 기준 초. 소수 2자리 |
| `endSeconds` | number | O | 구간 끝 |
| `text` | string | O | 해당 구간 텍스트 |

[4.7 세션 녹음 STT](#47-세션-녹음-stt-변환) 의 **응답 형식**이면서 [4.2 최종 회의록](#42-최종-회의록-생성) 의 **요청 형식**이다. **양쪽 다 필드 이름이 `utterances` 다** — 백엔드가 STT 응답을 저장해 두었다가 회의가 끝나면 그대로 되돌려 보내면 된다. 변환도 개명도 필요 없다.

> STT 를 받는 엔드포인트는 이제 `final-summary` 하나이고, 그건 `utterances`(`Utterance[]`)를 받는다.

---

## 4. 엔드포인트 상세

### 4.1 실시간 챗봇

```
POST /ai/chat/completions
```

프로젝트 문서·회의 정보를 DB에서 찾아 답하는 챗봇.

**의미 검색은 LLM 호출 전에 서버가 먼저 돌린다.** 사용자 질문으로 문서 조각을 검색해 시스템 프롬프트에 실어 보내므로, 모델이 DB 를 안 보고 "문서에 없습니다" 라고 단언하는 경로가 없다. 나머지 도구(회의 목록 등)는 필요할 때만 Function Calling 으로 호출한다 (최대 5턴).

**요청**

```json
{
  "userPrompt": "우리 로그인 정책이 어떻게 돼 있어?",
  "memberId": 1,
  "projectId": 1
}
```

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `userPrompt` | string | O | 사용자 질문 |
| `memberId` | int | O | 백엔드가 인증 정보에서 채운다 |
| `projectId` | int | O | 현재 보고 있는 프로젝트 |

> **필드는 이 셋뿐이다.** 예전에 있던 `context` · `outputFormat` · `currentUrl` 은 제거했다. 출력은 항상 마크다운이다. 정의되지 않은 필드는 Pydantic 이 조용히 버리므로 옛 스펙대로 보내도 `422` 는 나지 않는다.

**응답 `200`**

```json
{ "summary": "구글 소셜 로그인(Google OAuth 2.0) 단일 방식만 지원합니다 [API 명세서](projects/7/documents/2222-...). 다만 7/29 회의에서 GitHub OAuth 를 추가하기로 했습니다 [7/29 API 규격 확정 회의](projects/7/documents/1111-...)." }
```

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `summary` | string | 마크다운 답변. **필드는 이것 하나뿐이다** |

**출처는 답변 안에 마크다운 링크로 박혀 나온다.**

```
[문서 제목](projects/{projectId}/documents/{documentId})
```

프론트는 마크다운만 렌더링하면 클릭 가능한 문서 링크가 된다. 별도 `sources` 배열을 파싱할 필요가 없다.

> **링크는 서버가 만든다.** 모델에게는 `[1]`, `[2]` 같은 번호만 쓰게 하고, `chat/service.py` 의 `link_citations()` 가 그 번호를 실제 링크로 치환한다. 36자짜리 UUID 를 모델이 옮겨 적으면 한 글자씩 틀리기 때문이다 — 번호는 짧아서 안 틀리고, 서버가 바꾸면 100% 정확하다.

> **같은 문서가 연달아 인용되면 링크는 하나만 남는다.** 같은 회의록의 여러 절이 함께 검색되는 일이 흔한데, 그대로 두면 똑같은 링크가 나란히 두 번 찍힌다.

> **모델이 지어낸 번호는 삭제된다.** 검색 결과에 없는 `[9]` 같은 것은 가리킬 문서가 없으므로 답변에서 제거하고 서버 로그에 남긴다.

> **URL 은 상대 경로다** (`projects/...`, 앞에 `/` 없음). 프론트 라우팅이 다르면 `chat/service.py` 의 `DOCUMENT_URL` 상수 한 줄만 고치면 된다.

**챗봇이 볼 수 있는 것** — 문서 조각은 **미리 검색해 프롬프트에 실려 있고**, 그 외에 아래 5개 도구가 붙어 있다. 전부 `memberId` 의 프로젝트 멤버십을 검증한다.

| 도구 | 파라미터 | 하는 일 |
| --- | --- | --- |
| `list_meetings` | — | 회의 목록(ID·제목·시작 시각·상태) 최근 순, 최대 30건 |
| `get_meeting_info` | `meeting_id` | 특정 회의의 식순·세션별 목표 |
| `get_project_details` | — | 프로젝트 이름·설명·멤버 명단·인터뷰 답변 (회의 내용은 없다) |
| `search_documents` | `keyword` | `documents` 제목/본문 **키워드(ILIKE) 검색** → 목록만 (최대 20건) |
| `get_document_content` | `document_id` | 문서 UUID로 본문 전체 |

`project_id` 는 모든 도구에서 **세션 값으로 강제 치환**된다. LLM 이 무엇을 넣든 무시한다.

**`list_meetings` → `get_meeting_info` 체이닝** — "API 규격 확정 회의 식순이 어떻게 돼?" 처럼 회의를 이름으로 물으면, 목록에서 `meeting_id` 를 찾은 뒤 식순을 조회한다. 예전에는 ID 를 알아낼 방법이 없어 `get_meeting_info` 에 사실상 닿지 못했다.

**회의 상태는 DB 가 판정한다** — `취소됨` / `종료됨` / `예정` / `진행중`. 날짜만 주면 모델이 "끝났나요?" 를 틀리게 답한다.

**의미 검색이 어떻게 도나** — [1.3 임베딩 동기화](#13-임베딩-동기화-백엔드가-할-일-없음) 의 흐름을 그대로 탄다. 문서를 절 단위로 잘라 벡터를 만들어 두고(`document_chunks`), 질문 벡터와 가까운 조각 5개(`RAG_TOP_K`)를 `WHERE project_id` 로 걸러 가져온다. 검색 직전에 바뀐 문서만 자동으로 다시 임베딩한다.

> **관련도 컷라인은 아직 열려 있다.** `RAG_MAX_DISTANCE`(절대 바닥) / `RAG_RELATIVE_WINDOW`(1등과의 거리 차) 두 필터가 코드에 들어가 있지만 기본값이 `2.0` = **사실상 무필터**다. 지금은 조각 수가 적어 컷라인을 정할 근거가 없다 — 실제 회의록이 쌓인 뒤 `python dev/rag_distances.py <projectId> <memberId> "질문"` 으로 거리 분포를 보고 두 값을 좁히면 된다. 그때까지는 아무리 먼 조각이라도 5개를 채워 넣는다.

**비멤버 요청은 검색 단계에서 걸러진다.** 그 경우 남은 도구도 전부 같은 이유로 막히므로 아예 비활성화하고, 모델이 권한 없음을 안내한다 (`200` 응답).

> **제약 (프론트 문구 작성 시 참고)**
> - `search_documents` 에 카테고리 필터가 없어 "회의록만" 좁힐 수 없다.
> - 회의 목록은 **최근 30건**까지다. 그보다 오래된 회의는 목록에 안 나오고, 내용은 회의록 문서로만 찾을 수 있다.
> - `gpt-4.1-mini` 라 여러 건을 요약할 때 상태를 뭉뚱그리는 일이 있다(취소된 회의를 "종료됨" 으로 묶는 등). 직접 물으면 정확히 답한다.
> - 이메일 등 개인정보 조회 도구는 의도적으로 넣지 않았다.
> - `pgvector` 를 못 쓰는 환경이면 의미 검색이 **키워드 검색으로 조용히 폴백**한다. 응답은 `200` 이고 품질만 떨어지므로 기동 로그를 봐야 안다.

**응답 시간** — 실측(gpt-4.1-mini + 실제 GMS·pgvector, 10문항) **평균 2.8초**, 최대 4.9초. 검색이 항상 돌지만 조각을 프롬프트에 미리 실어 보내 GMS 왕복이 보통 1회로 끝난다. 회의 도구까지 타면 3~5초.

---

### 4.2 최종 회의록 생성

```
POST /ai/meetings/final-summary
```

**필드가 `utterances` 하나뿐이다.** 백엔드가 저장해 둔 회의 전체 발화를 회의가 끝난 뒤 배열로 담아 보내면, AI 서버는 그것만 읽고 회의록을 쓴다. **DB 를 아예 보지 않는다** — 요청 본문만으로 완결되는 순수 생성 엔드포인트이고, `template-recommend` · `generate` 와 같은 성격이다.

> **빠진 필드와 이유** — 예전 스펙에 있던 것들이 전부 없어졌다.
> | 필드 | 왜 없앴나 |
> | --- | --- |
> | `memberId` · `projectId` | DB 를 보지 않게 되어 쓸 데가 없다. **멤버십 검증도 없고 `403` 도 없다** |
> | `meetingTitle` · `purpose` · `decisionGoal` | 모델이 대화 내용에서 파악한다. 회의록 제목까지 직접 쓴다 |
> | 프로젝트 문서 | 참조하지 않는다. 예전의 `documents` 전량 조회는 제거됐다 |
> | `sessionSummaries` | 세션 요약 엔드포인트 자체가 없어졌다 |

> **프로젝트 문서를 참조하지 않는다.** 회의록은 그 회의에서 **실제로 나온 말**만 근거로 삼는다. 문서를 함께 넣으면 모델이 문서에 적힌 내용을 이번 회의의 결정으로 옮겨 적는 일이 생긴다. 기존 문서와 부딪히는 지점을 찾는 일은 [4.6 문서 갱신](#46-문서-갱신) 이 따로 담당한다.

**요청**

```json
{
  "utterances": [
    { "startSeconds": 0.0, "endSeconds": 4.24, "text": "오늘은 로그인 방식을 정하겠습니다." },
    { "startSeconds": 4.24, "endSeconds": 9.1, "text": "구글 로그인으로 단일화하는 게 좋겠습니다." }
  ]
}
```

| 필드 | 타입 | 필수 | 기본값 | 비고 |
| --- | --- | --- | --- | --- |
| `utterances` | **`Utterance[]`** | **O** | 없음 | 회의 전체 STT. **유일한 입력이다.** `session-transcribe` 응답의 `utterances` 를 그대로 넣는다 |

> **인증이 전혀 없다.** 이 엔드포인트는 프로젝트 데이터를 읽지 않으므로 남의 데이터가 새어 나갈 경로는 없다. 다만 아무나 호출하면 gpt-5 토큰을 소모시킬 수 있으므로, **AI 서버 포트를 외부에 열지 않는다**는 전제가 여전히 유효하다. 백엔드는 자기 엔드포인트에서 인증·멤버십을 검증한 뒤 이 API 를 부르면 된다.

> **`utterances` 는 [4.7 세션 녹음 STT](#47-세션-녹음-stt-변환) 응답의 `utterances` 와 이름도 타입도 같다.** 저장해 두었다가 **그대로 되돌려 보내면 된다** — 변환이 필요 없다.

> **화자가 회의록에 담기지 않는다.** `Utterance` 에는 `speaker` 가 없어서 "누가 무엇을 주장했는지" 를 쓸 수 없다. 프롬프트가 모델에게 **화자를 지어내지 말라고 명시**하므로 이름을 만들어 붙이지는 않지만, 대신 대립 의견은 "어떤 입장들이 있었는지" 로만 정리되고 후속 작업의 담당자는 대화에서 이름이 직접 불린 경우가 아니면 **'담당 미정'** 으로 남는다. 화자가 필요하면 백엔드가 참가자별로 따로 녹음해 [4.7](#47-세션-녹음-stt-변환) 을 각각 호출하고, 화자를 붙여 직접 조립해야 한다.

> **시각은 `mm:ss` 로 변환해 프롬프트에 들어간다.** `startSeconds` 만 쓰고 `endSeconds` 는 쓰지 않는다. 한 시간을 넘으면 `h:mm:ss` 가 된다.

**응답 `200`**

```json
{ "finalSummary": "# 최종 회의록\n## 결정 사항\n..." }
```

**오류**

| 상태 | 상황 | `detail` |
| --- | --- | --- |
| `422` | `utterances` **누락** (빈 본문 `{}` 포함, 옛 이름 `transcripts` 로 보낸 경우 포함) | `Field required` (`type: missing`) |
| `422` | `utterances` 가 **빈 배열** `[]` | `List should have at least 1 item after validation, not 0` (`type: too_short`) |
| `422` | `utterances` 원소가 `Utterance` 형태가 아님 (예: `speaker`/`content` 를 보냄) | `Field required` — `startSeconds`/`endSeconds`/`text` 각각에 대해 |
| `502` | GMS 호출 실패, 빈 응답 | `AI 요약 생성 중 오류가 발생했습니다.` |

**`403` 은 없다.** 멤버십을 검증하지 않기 때문이다.

> **필드 이름이 `transcripts` → `utterances` 로 바뀌었다.** 옛 이름으로 보내면 `utterances` 누락으로 **`422`** 다 — 조용히 무시되지 않고 확실히 터진다.

> **그 밖의 옛 필드는 전부 조용히 무시된다.** `memberId` · `projectId` · `meetingTitle` · `purpose` · `decisionGoal` · `sessionSummaries` · `sectionSummaries` · `referenceDocuments` — Pydantic 이 정의되지 않은 필드를 버리므로 `422` 도 나지 않는다. **예전 스펙대로 만든 백엔드 코드는 오류 없이 동작하지만 그 값들이 프롬프트에 전혀 들어가지 않는다.** 회의 제목이 응답에 안 보이면 이 경우다.

> **`utterances` 는 필수이고 최소 1건이어야 한다.** 누락(`{}`)과 빈 배열(`[]`) **둘 다 `422`** 이고 gpt-5 호출은 나가지 않는다. 유일한 입력이라 자료 없이 호출되는 경로를 스키마에서 먼저 막는다 — 통과시키면 빈 양식만 담긴 회의록이 정상 응답(`200`)으로 저장돼 버린다.

> **정의되지 않은 필드는 오류가 아니다.** `{"utterances": [...], "memberId": 1, "meetingTitle": "..."}` 는 `200` 이고 `utterances` 만 남는다. 위 "빠진 필드와 이유" 표의 함정이 여기서 드러난다 — 예전 스펙대로 만든 백엔드 코드는 **오류 없이 통과하지만 그 값들이 버려진다.**

> **대화 기록 상한은 150,000자다** (`meetings/prompts/final_summary.py` 의 `MAX_UTTERANCE_CHARS`). 한국어 STT 가 타임스탬프까지 합쳐 분당 400~500자쯤 쌓이므로 **5~6시간 분량**이고, 정상 회의를 거르는 선이 아니라 폭주 입력 방어선이다. 여기 걸리면 회의가 길어서가 아니라 무언가 잘못됐다고 보면 된다.
>
> 넘으면 그 지점부터 버리고 `(대화가 길어 이후 발화는 생략되었습니다.)` 를 붙인다. 이 표시가 없으면 모델이 잘린 마지막 발화를 회의의 끝으로 읽고 있지도 않은 결론을 지어낸다.
>
> **잘려도 응답은 `200` 이고 알릴 방법이 없다.** 백엔드는 보낸 `utterances` 의 총 글자 수로만 짐작할 수 있다. 실제로 잘리는 일이 생기면 응답에 플래그를 넣는 편이 낫다.

---

### 4.3 맞춤형 문서 템플릿 추천

```
POST /ai/documents/template-recommend
```

프로젝트 이름·설명과 인터뷰의 **질문·답변 전체**를 근거로 어떤 서류를 만들면 좋을지 추천한다. **프로젝트 생성 시점 기능이라 DB 를 보지 않는다** — 아직 참조할 기존 문서가 없기 때문에 `memberId` / `projectId` 도 받지 않는다.

**요청**

```json
{
  "projectName": "세컴 회의 비서",
  "projectDescription": "회의 음성을 STT로 받아 회의록을 자동 생성하는 협업 툴",
  "questions": [
    { "question": "팀 규모는 어떻게 되나요?", "answer": "6명" },
    { "question": "가장 걱정되는 부분은?", "answer": "" }
  ]
}
```

| 필드 | 타입 | 필수 | 기본값 | 비고 |
| --- | --- | --- | --- | --- |
| `projectName` | string | O (비면 422) | — | 사용자가 입력한 프로젝트 이름 |
| `projectDescription` | string | X | `""` | 사용자가 입력한 프로젝트 설명 |
| `questions` | object[] | X | `[]` | 인터뷰 문답 전체를 순서대로. 빈 배열 가능 |
| `questions[].question` | string | O (비면 422) | — | 항목이 있다면 질문은 필수 |
| `questions[].answer` | string | X | `""` | 빈 답변은 추천 근거에서 제외된다 |

**응답 `200`**

```json
{
  "recommendedTemplates": [
    { "title": "요구사항 명세서", "description": "STT 정확도·지연, 화자분리, 식순 요약, RAG 범위 요구정의." }
  ],
  "additionalTemplates": [
    { "title": "API 명세서", "description": "업로드, STT결과, 요약, RAG검색, 갱신안, 인증 API 정의." }
  ]
}
```

| 필드 | 타입 | 비고 |
| --- | --- | --- |
| `recommendedTemplates` | object[] | 꼭 필요한 서류. 비면 `[]` |
| `additionalTemplates` | object[] | 필수는 아니지만 추가하면 좋은 서류. 비면 `[]` |

원소는 `title` / `description` 두 키뿐이다.

- **`title` 은 아래 14종 중 하나로 보장된다.** 프롬프트로 목록을 고정하고, 서버가 목록 밖 제목을 걸러낸다. 그대로 `documents/generate` 의 `title` 로 넘기면 된다. (`generate` 는 목록 밖 제목도 받지만, **추천은 큐레이션된 14종에서만 한다.**)
- **개수는 고정이 아니다.** 각 3~5개를 요청하지만 LLM 판단이라 달라질 수 있다. 실측 `5+5`, `5+4`.
- `description` 은 한 문장 60자 이내(실측 평균 31자, 최대 38자). 프롬프트 제약이라 100% 보장은 아니다.

**카탈로그 14종** (`ai/documents/catalog.py` 의 `DOCUMENT_TEMPLATE_CATALOG`)

> 프로젝트 기획서 · 요구사항 명세서 · 기능 명세서 · 사용자 스토리 정의서 · UX/UI 설계서 · 시스템 아키텍처 설계서 · API 명세서 · 데이터베이스 설계서(ERD) · 테스트 계획서 · 개발 일정 및 역할 분담표 · 코딩 컨벤션 문서 · 배포 및 운영 가이드 · 보안·개인정보 처리 계획서 · 위험 관리 계획서

여기에 `사전 회의록` 을 더한 15종이 [4.4 서류 생성](#44-서류-생성) 에서 **전용 목차를 갖는** 서류다. (사전 회의록은 백엔드가 항상 포함시키므로 추천 대상에서 뺐다)

**오류**

| 상태 | 상황 | `detail` |
| --- | --- | --- |
| `422` | `projectName` 누락·빈 문자열, `question` 이 빈 문자열 | Pydantic 기본 형식 |
| `502` | GMS 호출 실패 | `AI 요약 생성 중 오류가 발생했습니다.` |
| `502` | 응답이 JSON 으로 읽히지 않음 | `AI 템플릿 추천 결과를 해석하지 못했습니다.` |

**소요 시간** — `gpt-5` 로 실측 36~62초. `gpt-5-nano` 로 바꾸면 26~42초.

---

### 4.3.1 사전 인터뷰 질문 추천

```
POST /ai/documents/question-recommend
```

프로젝트 이름·설명과 **지금까지의 인터뷰 문답**을 보고, 프로젝트를 구체화할 새 인터뷰 질문을 최대 5개 만들어 준다. 인터뷰 진행 중에 부르는 API 라 가벼운 모델(gpt-4.1-mini)을 쓴다. DB 미접근.

**요청** — [4.3 문서 템플릿 추천](#43-맞춤형-문서-템플릿-추천) 과 **완전히 같은 형식**이다 (같은 DTO 재사용 가능).

```json
{
  "projectName": "세컴 회의 비서",
  "projectDescription": "회의 음성을 STT로 받아 회의록을 자동 생성하는 협업 툴",
  "questions": [
    { "question": "프로젝트 목표는 무엇인가요?", "answer": "회의 기록 부담을 없애는 것" }
  ]
}
```

답하지 않은 질문(`answer: ""`)도 함께 보내는 것이 좋다 — 이미 있는 질문과 겹치지 않게 새 질문을 만드는 근거가 된다.

**응답 `200`**

```json
{
  "questions": [
    { "recommendQuestion": "타깃 사용자 그룹과 그들의 요구 사항은 무엇인가요?" },
    { "recommendQuestion": "핵심 기능들의 우선순위는 어떻게 되나요?" }
  ]
}
```

| 필드 | 타입 | 비고 |
| --- | --- | --- |
| `questions` | object[] | 최대 5개. 추천할 것이 없으면 `[]` |
| `questions[].recommendQuestion` | string | 새 질문. 요청에 있던 질문과 겹치지 않게 서버가 걸러낸다 |

**오류**

| 상태 | 상황 | `detail` |
| --- | --- | --- |
| `422` | `projectName` 누락·빈 문자열, `question` 이 빈 문자열 | Pydantic 기본 형식 |
| `502` | GMS 호출 실패 / 응답이 JSON 으로 안 읽힘 | `AI 질문 추천 결과를 해석하지 못했습니다.` 등 |

**소요 시간** — mini 라 실측 1~2초. 인터뷰 화면에서 동기 대기해도 된다.

---

### 4.4 서류 생성

```
POST /ai/documents/generate
```

서류 **한 건**을 생성한다. 여러 건이 필요하면 백엔드가 이 API 를 병렬로 여러 번 호출한다.

> **왜 한 건씩인가** — 한 요청에 여러 서류를 담으면 모델이 한 응답 안에서 분량을 배분해
> 뒤쪽 서류가 목차만 남은 껍데기가 되고, 요청 하나가 수 분씩 걸려 타임아웃에 걸린다.

**요청**

```json
{
  "projectName": "세컴 회의 비서",
  "projectDescription": "회의 음성을 STT로 받아 세션별 요약과 최종 회의록을 자동 생성하는 협업 툴",
  "questions": [
    { "question": "팀 규모는 어떻게 되나요?", "answer": "6명" }
  ],
  "title": "요구사항 명세서",
  "description": "STT·요약·RAG 기능/비기능 요구사항",
  "siblingTitles": ["사전 회의록", "프로젝트 기획서", "API 명세서"]
}
```

| 필드 | 타입 | 필수 | 기본값 | 설명 |
| --- | --- | --- | --- | --- |
| `projectName` | string | O (비면 422) | — | 사용자가 입력한 프로젝트 이름 |
| `projectDescription` | string | X | `""` | 사용자가 입력한 프로젝트 설명 |
| `questions` | object[] | X | `[]` | 인터뷰 문답. 빈 배열 가능 |
| `questions[].question` | string | O (비면 422) | — | 항목이 있다면 질문은 필수 |
| `questions[].answer` | string | X | `""` | 빈 답변은 생성 근거에서 제외된다 |
| `title` | string | O | — | 만들 서류 이름. **자유 문자열** |
| `description` | string | X | `""` | 이 서류에 담을 내용 한 줄 |
| `siblingTitles` | string[] | X | `[]` | 이번에 함께 만드는 다른 서류 제목 |

프로젝트 정보(`projectName`/`projectDescription`/`questions`)는 [4.3 문서 템플릿 추천](#43-맞춤형-문서-템플릿-추천) 과 필드 이름·형식이 같다. 같은 DTO 를 재사용하면 된다.

#### `siblingTitles` 를 꼭 채울 것

각 호출이 독립이라 **이걸 안 넘기면 서류끼리 내용이 겹친다.** 기획서와 요구사항 명세서가 같은
얘기를 반복하거나, 서류마다 기능 이름을 다르게 쓴다.

이번에 만드는 전체 목록을 그대로 넣으면 된다. **자기 자신이 포함돼 있어도 서버가 제외**하므로
호출마다 배열을 다시 만들 필요가 없다.

#### `title` 처리 방식

제목을 제한하지 않는다. 다만 **아는 서류인지에 따라 생성 방식이 다르다.**

| | 아는 서류 (아래 15종) | 그 외 |
| --- | --- | --- |
| 목차 | 서류별 **큐레이션된 전용 목차** 사용 | LLM 이 제목을 보고 스스로 구성 |
| 응답 `title` | **표준 표기로 정규화**되어 돌아옴 | 요청한 제목 그대로 |
| 품질 | 일정함 | 제목이 명확할수록 좋아짐 |

> **아는 서류 15종** — 사전 회의록 · 프로젝트 기획서 · 요구사항 명세서 · 기능 명세서 · 사용자 스토리 정의서 · UX/UI 설계서 · 시스템 아키텍처 설계서 · API 명세서 · 데이터베이스 설계서(ERD) · 테스트 계획서 · 개발 일정 및 역할 분담표 · 코딩 컨벤션 문서 · 배포 및 운영 가이드 · 보안·개인정보 처리 계획서 · 위험 관리 계획서
>
> 목차 정의는 `ai/documents/catalog.py` 의 `DOCUMENT_OUTLINES` 에 있다. 카탈로그에 서류를
> 추가하고 목차를 빠뜨리면 서버가 기동을 거부한다(import 시 assert).

정규화는 공백과 중점을 무시한다. `"프로젝트기획서"` → `"프로젝트 기획서"`.
**요청한 문자열과 응답 `title` 이 다를 수 있으니 저장할 때는 응답 값을 쓸 것.**

> **오타가 그대로 문서가 된다.** 목록 밖 제목을 거절하지 않으므로 `"요구사항 명세써"` 를 보내면
> 조용히 생성된다. 프론트에서 **추천 목록으로 고른 제목은 편집 못 하게 막는 편이 안전하다.**

**응답 `200`**

```json
{ "title": "요구사항 명세서", "content": "# 요구사항 명세서\n## 1. 기능 요구사항\n..." }
```

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `title` | string | 정규화된 제목 (목록 밖이면 요청값 그대로) |
| `content` | string | 마크다운 본문. `# {title}` 로 시작한다 |

**오류**

| 상태 | 상황 | `detail` |
| --- | --- | --- |
| `422` | `title` 이 비었거나 공백뿐 | `서류 제목이 비어 있습니다.` |
| `422` | `projectName`/`title` 누락, `question` 이 빈 문자열 | Pydantic 기본 형식 |
| `502` | GMS 호출 실패 | `AI 요약 생성 중 오류가 발생했습니다.` |
| `502` | 생성 결과가 비어 있음 | `AI 가 서류 내용을 생성하지 못했습니다.` |

실패는 그 서류 하나에만 국한된다. 재시도는 같은 요청을 다시 보내면 된다.

#### 성능과 동시 호출 — 중요

| 항목 | 값 |
| --- | --- |
| 1건 소요 | **58~125초** (`gpt-5`, 3건 병렬 시 58 / 64 / 69초) |
| 서버 동시 호출 상한 | **5건 (프로세스 전역)** |
| 서버 내부 타임아웃 | 180초 |

**백엔드도 동시 호출을 5건으로 맞춰야 한다.**

AI 서버는 전역 세마포어로 GMS 동시 호출을 5로 묶는다. 백엔드가 10건을 한꺼번에 쏘면
**뒤 5건은 앞 5건이 끝날 때까지 HTTP 요청 안에서 대기**한다. 그러면 그 요청들의 응답 시간이
140~250초가 되어 180초 타임아웃에 걸린다.

```java
// Java 21 가상 스레드 + 동시 5건 제한
var gate = new Semaphore(5);
try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
    var futures = documents.stream()
        .map(d -> executor.submit(() -> {
            gate.acquire();
            try { return aiClient.generate(project, d, siblingTitles); }
            finally { gate.release(); }
        }))
        .toList();
    // 완료되는 대로 저장
}
```

- **호출당 타임아웃**: 180초 이상
- **전체 소요**: `ceil(N / 5) × 약 70~125초` — 10건이면 2배치, 3~4분
- **완료되는 대로 DB 에 저장**하면 새로고침 시 완성된 것부터 보인다.

---

### 4.5 갱신 대상 문서 선별

```
POST /ai/documents/revision-document
```

최종 회의록과 **문서 제목 목록**만 보고, 고쳐야 할 문서의 제목을 추린다. 본문도 DB 도 보지 않는다 — 요청 본문만으로 완결된다.

[4.6 문서 갱신](#46-문서-갱신) 의 앞단이다. 그쪽은 문서 **1건당 gpt-5 호출 1회**라 문서가 20개면 20번 나간다. 여기서 3~4건으로 줄여두면 그만큼 아낀다. 모델도 `gpt-4.1-mini` 라 보통 1~5초에 끝난다.

**요청**

```json
{
  "meetingNote": "# 로그인 방식 확정 회의\n## 결정 사항\n- 소셜 로그인은 구글 단일로 간다\n...",
  "documentTitles": ["요구사항 명세서", "API 명세서", "화면 설계서"]
}
```

| 필드 | 타입 | 필수 | 비고 |
| --- | --- | --- | --- |
| `meetingNote` | string | O | 최종 회의록 전문(마크다운). 빈 문자열이면 `422` |
| `documentTitles` | string[] | O | 프로젝트 문서 제목 전체. **빈 배열이면 `422`** (고를 것이 없는데 LLM 을 부르는 건 낭비다) |

**응답 `200`**

```json
{ "titles": ["API 명세서", "요구사항 명세서"] }
```

> **`titles` 는 항상 `documentTitles` 의 부분집합이다.** 모델이 목록에 없는 제목을 지어내면 서버가 걸러내고, 공백만 다르게 온 제목은 **요청에 적힌 표기로 되돌려** 준다. 그래서 응답을 제목 문자열 그대로 매칭에 써도 된다. 고칠 문서가 없으면 빈 배열이다.

> **회의록 자신은 빼고 보내라.** `category: "MEETING_NOTE"` 문서까지 넣으면 회의록을 고치라는 답이 나온다. 4.6 도 백엔드가 준 것을 그대로 고치므로, 걸러내는 건 백엔드 몫이다.

> **제목만 보는 판단이다.** 본문을 읽지 않으므로 놓치는 문서가 있을 수 있다. 확실하게 훑어야 하는 경우라면 이 단계를 건너뛰고 4.6 을 바로 부르면 된다.

> **회의록이 길면 앞 12,000자만 쓴다** (`documents/prompts/revision_document.py` 의 `MAX_MEETING_NOTE_CHARS`). 넘으면 그 지점부터 버린다.

**오류**

| 상태 | 상황 | `detail` |
| --- | --- | --- |
| `422` | `meetingNote` 누락 또는 빈 문자열 | Pydantic 검증 오류 배열 |
| `422` | `documentTitles` 누락 또는 빈 배열 | `List should have at least 1 item after validation, not 0` |
| `502` | GMS 호출 실패, JSON 파싱 실패 | `AI 선별 결과를 해석하지 못했습니다.` 등 |

**`403` 은 없다.** `memberId` 를 받지 않아 멤버십 검증 자체가 없다 — 백엔드가 먼저 검증할 것.

---

### 4.6 문서 갱신

```
POST /ai/documents/revision-suggest
```

최종 회의록을 근거로 문서 **1건**을 고쳐 **전문**으로 돌려준다. DB 를 보지 않는다 — 제목·현재 본문·회의록을 요청으로 받아 그것만 읽는다. 저장은 하지 않는다.

**문서 1건당 요청 1건이다.** 여러 문서를 고치려면 백엔드가 이 API 를 병렬로 부른다. 대상을 고르는 일은 [4.5 갱신 대상 문서 선별](#45-갱신-대상-문서-선별) 이 앞단에서 맡는다.

**요청**

```json
{
  "title": "API 명세서",
  "content": "# API 명세서\n## 인증\n로그인은 구글 소셜 로그인만 지원한다.\n...",
  "meetingNote": "# 로그인 방식 확정 회의\n## 결정 사항\n- GitHub OAuth 도 허용한다\n..."
}
```

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `title` | string | O | 고칠 문서의 제목. 응답에 그대로 실려 돌아온다 — 병렬 호출에서 응답을 짝짓는 데 쓴다 |
| `content` | string | O | 그 문서의 **현재 본문 전문**(마크다운). **20,000자 이하** |
| `meetingNote` | string | O | 근거가 되는 최종 회의록 전문(마크다운). 12,000자를 넘으면 앞부분만 본다 |

**응답 `200`**

```json
{
  "title": "API 명세서",
  "content": "# API 명세서\n## 인증\n로그인은 구글 소셜 로그인(Google OAuth 2.0)과 GitHub OAuth 두 가지를 지원한다.\n..."
}
```

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `title` | string | 요청의 `title` 을 그대로 돌려준다 |
| `content` | string | 고친 **문서 전문**. 그대로 `PUT /projects/{projectId}/documents/{id}` 에 쓰면 된다 |

> **고칠 곳이 없으면 원문과 (거의) 같은 내용이 돌아온다.** "변경 없음" 을 알리는 별도 필드가 없다. 백엔드가 원문과 비교해 실제로 달라졌을 때만 저장하면 불필요한 `updated_at` 갱신을 막을 수 있다.

> **`content` 는 사람이 확인해야 한다.** LLM 이 문서 전체를 다시 쓰므로 회의와 무관한 문장까지 손댈 여지가 있다. 프롬프트가 "바꾸지 않을 곳은 한 글자도 건드리지 말 것" 을 반복해 못박지만 보장은 아니다. **원문 ↔ 응답 diff 를 보여주고 사용자 승인을 받는 UI 가 필요하다.**

> **본문이 20,000자를 넘으면 `422` 다.** 잘라서 프롬프트에 넣으면 잘린 뒷부분이 응답(전문)에서 통째로 사라진다. 조용히 날리느니 거절한다. (`documents/prompts/revision_suggest.py` 의 `MAX_DOC_CHARS`)

> **응답이 원문의 절반 미만이면 `502` 로 막는다.** 모델이 문서를 요약하거나 "...(이하 동일)" 로 줄여 보내는 실패를 잡는다. 길이는 조잡한 신호지만, 백엔드가 그대로 저장해 본문 대부분이 사라지는 사고만은 확실히 막는다. (`documents/service.py` 의 `_looks_complete`)

**오류**

| 상태 | 상황 | `detail` |
| --- | --- | --- |
| `422` | `title` / `content` / `meetingNote` 누락 또는 빈 문자열 | Pydantic 검증 오류 배열 |
| `422` | `content` 가 20,000자 초과 | `문서 본문이 너무 깁니다. 20000자 이하여야 합니다 (현재 N자).` |
| `502` | GMS 호출 실패, 빈 응답 | `AI 요약 생성 중 오류가 발생했습니다.` |
| `502` | 응답이 원문의 절반 미만 | `AI 가 문서 전문을 온전히 돌려주지 못했습니다.` |

**`403` 은 없다.** `memberId` 를 받지 않아 멤버십 검증 자체가 없다 — 백엔드가 먼저 검증할 것.

#### 성능과 동시 호출

- **호출당 타임아웃**: 180초 이상. 응답이 문서 전문이라 [4.4 서류 생성](#44-서류-생성) 과 비슷하게 걸린다.
- [4.4 서류 생성](#44-서류-생성) 과 **같은 세마포어(상한 5)** 를 공유한다. 두 기능이 동시에 몰려도 GMS 로는 5건까지만 나간다.
- 문서 N건이면 **`ceil(N / 5) × 약 70~125초`**. 그래서 4.5 로 대상을 3~4건으로 줄여두는 것이 의미가 있다.

#### 적용할 때 지킬 것

- **수정 권한 제약을 먼저 확인할 것.** `PUT /projects/{projectId}/documents/{id}` 는 **작성자 본인만** 통과한다(`403 DOC_002`). AI 가 생성한 문서의 작성자는 생성을 실행한 한 사람이므로, 다른 참석자가 갱신을 시도하면 막힌다. 정책을 정해야 한다.
- **덮어쓰기 주의.** `PUT` 은 `category`/`title`/`content` 전체 교체이고 `documents` 에는 `version` 컬럼이 없다. 사용자가 검토하는 동안 누가 그 문서를 편집했다면 그 편집이 사라진다. 요청 시점의 `content` 를 통째로 다시 쓴 결과라 더욱 그렇다.

---

### 4.7 세션 녹음 STT 변환

```
POST /ai/meetings/session-transcribe
```

세션 녹음을 텍스트로 변환한다. **AI 서버가 `audioUrl` 을 직접 내려받아** whisper-1 로 보낸다. 파일을 백엔드가 중계할 필요는 없다.

**요청**

```json
{
  "audioUrl": "https://storage.example.com/recordings/session-42.m4a?X-Amz-Signature=...",
  "language": "ko"
}
```

| 필드 | 타입 | 필수 | 기본값 | 설명 |
| --- | --- | --- | --- | --- |
| `audioUrl` | string | O | — | 서명된(pre-signed) 오디오 URL. **URL 경로에 확장자가 있어야 한다** (아래 참고) |
| `language` | string | X | `"ko"` | ISO-639-1. 빈 문자열이면 whisper 가 자동 판별한다 |

**응답**

```json
{
  "utterances": [
    { "startSeconds": 0.0, "endSeconds": 4.24, "text": "안녕하세요, 오늘 회의를 시작하겠습니다." },
    { "startSeconds": 4.24, "endSeconds": 8.44, "text": "먼저 지난주 진행 상황부터 보겠습니다." }
  ]
}
```

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `utterances[].startSeconds` | number | 녹음 시작 기준 초. 소수 2자리 |
| `utterances[].endSeconds` | number | 구간 끝 |
| `utterances[].text` | string | 해당 구간 텍스트 (앞뒤 공백 제거) |

음성이 없거나 전부 공백이면 `200` + `{"utterances": []}` 다.

#### 화자(speaker)는 알려주지 않는다 — 중요

whisper-1 은 화자 분리를 하지 않는다. `utterances` 는 "누가 말했나" 가 아니라 **시간으로 잘린 구간**이다. 이름이 발화자별 묶음처럼 읽히지만 그렇지 않다.

**`final-summary` 는 이 응답을 그대로 받는다.** 필드 이름까지 `utterances` 로 같아서 응답 본문을 그대로 요청 본문으로 쓸 수 있다 — 다만 그렇게 하면 최종 회의록에 화자가 담기지 않는다.

**다른 엔드포인트는 STT 를 받지 않는다.** `session-transcribe` 응답이 그대로 들어가는 곳은 `final-summary` 하나뿐이다.

**화자를 확정하려면 참가자별로 따로 녹음해 각각 호출한다.** 이 프로젝트에서는 LiveKit 참가자 identity 가 `memberId` 이므로(백엔드 `MeetingJoinService`), 트랙별 녹음 파일을 각각 이 API 로 보내면 화자가 정해진다. 한 파일에 여러 사람 목소리가 섞여 있으면 알아낼 방법이 없다.

#### `audioUrl` 에 확장자가 있어야 한다

whisper 는 **파일 이름의 확장자**로 오디오 포맷을 판별한다. 그래서 AI 서버는 URL 경로에서 확장자를 뽑아 쓴다 — 서명 쿼리스트링(`?X-Amz-Signature=...`)이 붙어 있어도 상관없다.

확장자가 없으면 다운로드 응답의 `Content-Type` 으로 역추적하고, 그것도 실패하면 `400` 이다. 스토리지가 `application/octet-stream` 을 주는 설정이면 **URL 에 확장자를 넣는 쪽이 안전하다.**

받는 확장자: `.mp3` `.mp4` `.mpeg` `.mpga` `.m4a` `.wav` `.webm`

#### 25MB 상한

whisper-1 의 제한이다. 넘으면 `400` 이고 실제 크기를 메시지에 담아준다. **긴 회의는 이걸 넘긴다** (32kbps m4a 로 대략 100분). 분할 변환은 아직 없다 — 세션 단위로 짧게 끊어 녹음하는 편이 안전하다.

#### 오류

| 상황 | 응답 |
| --- | --- |
| `audioUrl` 이 http/https 가 아님 | `400` |
| 확장자·`Content-Type` 모두로 포맷 판별 실패 | `400` |
| 25MB 초과 | `400` |
| 다운로드 실패 (서명 만료 403, 404, 타임아웃) | `502` `"녹음 파일을 내려받지 못했습니다."` |
| 내려받은 파일이 0바이트 | `502` |
| whisper 호출 실패 | `502` `"STT 변환 중 오류가 발생했습니다."` (whisper 응답 본문은 서버 로그) |

타임아웃은 다운로드 120초, 변환 300초다.

#### 응답 시간

`gpt-5` 계열만큼 느리지는 않지만 즉답도 아니다. 파일 다운로드 + 변환이라 **녹음 길이에 비례**한다. 프론트에서 동기 대기하게 만들지 말 것.

---

### 4.8 프로젝트 연혁 항목 생성

```
POST /ai/projects/timeline-entry
```

한 구간(1주)의 회의록·문서 변경과 **직전 구간 항목**을 받아, 연혁 항목 하나를 만든다.
과거 요약·미결·다음 구간 제안·직전 제안 채점이 **한 응답에 함께** 온다.

무엇을 한 구간으로 보는지, 무엇을 넣고 빼는지는 백엔드가 정한다 — `backend/docs/spec/project-timeline.md` 참고. 이 엔드포인트는 **DB 를 보지 않고** 받은 재료만 읽는다.

**요청**

```json
{
  "periodLabel": "2026-07-27 ~ 2026-08-02",
  "meetingNotes": [
    { "title": "2차 회의 (기능 정의 및 역할 분담)", "content": "# ...\n## 결정 사항\n..." }
  ],
  "appliedDocuments": ["쇼핑몰 요구사항 명세서", "ShopEasy 프론트엔드 기술 검토서"],
  "createdDocuments": ["ShopEasy 브랜드 컨셉 및 톤앤매너 정의서"],
  "previousEntry": { "headline": "...", "openIssues": [], "forecasts": [] }
}
```

| 필드 | 타입 | 필수 | 비고 |
| --- | --- | --- | --- |
| `periodLabel` | string | O | 사람이 읽는 구간 표기. 프롬프트에 그대로 들어간다 |
| `meetingNotes` | object[] | O | 그 구간의 회의록. **빈 배열이면 `422`** — 회의록이 없는 구간은 항목을 만들지 않는다 |
| `appliedDocuments` | string[] | O | 그 구간에 **적용된** 갱신의 문서 제목. 없으면 빈 배열 |
| `createdDocuments` | string[] | O | 그 구간에 새로 만들어진 문서 제목. 없으면 빈 배열 |
| `previousEntry` | object \| null | O | 직전 구간 응답 **그대로**. 첫 구간이면 `null` |

> **`previousEntry` 가 이 엔드포인트의 핵심 입력이다.** 미결 전환(`resolved`)과 제안 채점(`forecastReview`)이 전부 여기서 나온다. `null` 로 보내면 그 둘은 빈 배열로 온다.

**응답 `200`**

```json
{
  "headline": "MVP 스코프·R&R·마일스톤 확정",
  "decisions":   [{ "statement": "웹은 Next.js, 앱은 웹뷰로 시작", "rationale": "모바일 퍼스트 전제" }],
  "changedDocs": [{ "title": "쇼핑몰 요구사항 명세서", "summary": "MVP 범위·필터 UX 반영" }],
  "openIssues":  [{ "statement": "'500스코' 표현 의미 확인", "reason": "목표 지표 용어 불명확" }],
  "resolved":    [{ "statement": "파트별 R&R 산정", "evidence": "역할 분담표 확정" }],
  "forecasts":   [{ "horizon": "NEXT", "statement": "스프린트 1 시작",
                    "reason": "PM 액션 아이템: 내일 오전", "confidence": "HIGH" }],
  "forecastReview": [{ "statement": "PRD 작성 및 핵심 기능 범위 합의",
                       "verdict": "DONE", "evidence": "MVP 스코프 확정·요구사항 문서 반영" }]
}
```

| 필드 | 비고 |
| --- | --- |
| `headline` | 그 구간을 대표하는 **한 줄**. 25자 이내, 명사형. 회의 제목을 베끼지 않고 **결과**를 쓴다 |
| `decisions` | 회의록이 **확정된 것으로 적은 것만**. `결정 사항` 절이 있는지로 판단하지 않는다 — 확정된 것이 하나도 없을 때만 **빈 배열** |
| `changedDocs` | `appliedDocuments` 의 부분집합 |
| `openIssues` | 보류·다음 회의 안건, **담당이 미정인** 액션 아이템. 기한만 미정인 것은 제외 |
| `resolved` | `previousEntry.openIssues` 중 해소된 것 |
| `forecasts` | `horizon` 은 `NEXT` \| `AFTER_NEXT`, `confidence` 는 `HIGH` \| `LOW`. **`reason` 은 항상 채워진다** |
| `forecastReview` | `previousEntry.forecasts` **전부**에 대한 판정. `verdict` 는 `DONE` \| `NOT_DONE` \| `NOT_MENTIONED` |

#### 개수를 제한하지 않는다 — 중요

**모든 배열에 상한이 없다.** 회의에서 결정이 열 건 났으면 열 건 다 온다. 대신 **중요한 순서로 정렬**돼 오므로, 화면에서 앞부터 잘라 보여주면 된다.

실측(2026-08-06, 프로젝트 9 의 3구간)에서 상한을 두자 두 가지가 깨졌다.

- 잘린 미결·제안이 다음 구간의 `resolved` / `forecastReview` 입력에서 빠져 **추적에서 영구 누락**됐다.
- 모델이 상한을 **목표치로 읽어** 오히려 개수가 늘었다 (미결 3건 → 5건).

#### `NOT_MENTIONED` 를 `NOT_DONE` 으로 묶지 말 것

채점은 회의록과 문서 변경만 보고 판정한다. 그래서 **실제로 안 한 것**과 **했지만 회의에서 언급되지 않은 것**을 구분할 수 없는 경우가 많다. 후자는 `NOT_MENTIONED` 로 온다. 둘을 합쳐 세면 채점이 팀을 실제보다 나쁘게 평가한다.

#### 오류

| 상태 | 상황 | `detail` |
| --- | --- | --- |
| `422` | `meetingNotes` 누락 또는 빈 배열 | Pydantic 검증 오류 배열 |
| `502` | GMS 호출 실패, JSON 파싱 실패 | `연혁 항목을 생성하지 못했습니다.` |

**`403` 은 없다.** `memberId` 를 받지 않아 멤버십 검증이 없다 — 백엔드가 먼저 검증할 것.

#### 응답 시간

모델은 `gpt-5` 다. 구간당 **20초~2분**. 주 1회 배치라 동기 대기가 문제되지 않지만, 사용자가 재생성을 요청하는 경로에서는 문서 갱신과 같이 **비동기로 처리**해야 한다.

---

## 5. 회의 라이프사이클 — 언제 무엇을 부르나

실제 호출 순서. 괄호 안은 그 단계에서 쓰는 백엔드 API.

**1단계 · 회의 준비** — 회의와 세션(식순)을 사용자가 직접 입력해 `PUT /meetings/{meetingId}/sessions` 로 저장한다. **세션 초안을 추천해 주는 AI 엔드포인트는 없다.** (필요하면 새로 만들어야 한다)

**2단계 · 회의 시작 전** — 만들 서류를 정한다. `documents/template-recommend` 로 프로젝트에 맞는 서류를 추천받아 사용자가 고르고(직접 입력도 가능), 사전 회의록을 앞에 붙인다. 그다음 **서류마다 `documents/generate` 를 호출한다** — 동시 5건까지, 완료되는 대로 `documents` 에 저장. 회의·세션 정보는 필요 없다.

**3단계 · 회의 종료** — `final-summary` 호출. **백엔드가 저장해 둔 회의 전체 STT 를 `utterances` 에 싹 담아 보내는 것이 전부다.** 다른 필드는 없다 — 회의 제목도, `memberId`/`projectId` 도 보내지 않는다. AI 서버는 DB 를 보지 않으므로 **백엔드가 자기 엔드포인트에서 인증·멤버십을 먼저 검증해야 한다.** 결과를 `POST /projects/{projectId}/documents` 에 `category: "MEETING_NOTE"`, `meetingId` 를 넣어 저장. AI 서버가 따로 할 일은 없다.

**4단계 · 문서 갱신 검토 (선택)** — 최종 회의록이 저장된 뒤 사용자가 버튼을 누르면 두 번에 나눠 부른다.

1. `documents/revision-document` 에 회의록 + 문서 제목 전체를 보내 **고칠 문서를 추린다** (mini, 수 초).
2. 추려진 제목마다 `documents/revision-suggest` 를 **병렬 호출**한다. 제목·현재 본문·회의록을 보내면 고친 **전문**이 돌아온다 (gpt-5, 문서당 70~125초).

돌아온 `content` 를 원문과 diff 로 보여주고 **사용자 승인을 받은 뒤** 백엔드가 `PUT /projects/{projectId}/documents/{id}` 로 저장한다. AI 서버는 DB 를 보지 않으므로 **문서 본문을 백엔드가 먼저 조회해 실어 보내야 한다.**

**상시** — 사용자가 챗봇 창을 열면 `chat/completions`.

### 백엔드 데이터 출처 매핑

AI 요청 필드를 어디서 가져오는지.

| AI 요청 필드 | 출처 |
| --- | --- |
| `memberId` | `@AuthenticationPrincipal Long memberId` |
| `projectId` | 경로 변수 / 회의의 `Meeting.projectId` |
| `projectName` / `projectDescription` | `Project.projectName` / `Project.description` |
| `questions[]` | `project_interview_answer` 의 문답 (프로젝트 생성 인터뷰에서 저장한 것) |
| `utterances[]` | **소스 없음 ([8.1](#81-stt-대화-기록-저장소가-없다--가장-큰-공백) 참고)** |
| `meetingNote` | `documents` 의 최신 `category=MEETING_NOTE` 본문 (3단계에서 저장한 것) |
| `documentTitles` | `GET /projects/{projectId}/documents` 의 `title` 들. 회의록(`MEETING_NOTE`)은 빼고 보낼 것 |
| `revision-suggest` 의 `title` / `content` | 고칠 문서의 제목과 **본문**. 단건 조회 API 가 없어 지금은 가져올 방법이 없다 ([8.2](#82-문서-본문-조회-api가-없다) 참고) |
| 갱신의 기준 | 백엔드가 보낸 `content` 그 자체. 저장 시점에 문서가 바뀌었다면 그 편집을 덮어쓴다 |

---

## 6. 요청 방법

### 6.1 curl

```bash
# 챗봇
curl -X POST http://localhost:7777/ai/chat/completions \
  -H "Content-Type: application/json" \
  -d '{
    "userPrompt": "우리 로그인 정책이 어떻게 돼 있어?",
    "memberId": 1,
    "projectId": 1
  }'

# 최종 회의록 (gpt-5 — 최대 3분 걸릴 수 있으므로 --max-time 을 넉넉히)
curl -X POST http://localhost:7777/ai/meetings/final-summary \
  -H "Content-Type: application/json" \
  --max-time 200 \
  -d '{
    "utterances": [
      {"startSeconds": 0.0, "endSeconds": 4.24, "text": "오늘은 로그인 방식을 정하겠습니다."},
      {"startSeconds": 4.24, "endSeconds": 9.1, "text": "구글 로그인으로 단일화하죠."}
    ]
  }'

# 갱신 대상 문서 선별 (mini — 몇 초면 끝난다)
curl -X POST http://localhost:7777/ai/documents/revision-document \
  -H "Content-Type: application/json" \
  -d '{
    "meetingNote": "# 로그인 방식 확정\n## 결정 사항\n- 소셜 로그인은 구글 단일로 간다",
    "documentTitles": ["요구사항 명세서", "API 명세서", "화면 설계서"]
  }'

# 세션 녹음 STT (녹음 길이에 비례해 걸린다)
curl -X POST http://localhost:7777/ai/meetings/session-transcribe \
  -H "Content-Type: application/json" \
  --max-time 400 \
  -d '{"audioUrl": "https://storage.example.com/rec/session-42.m4a", "language": "ko"}'
```

Swagger(`http://localhost:7777/docs`)에서 **Try it out** 으로 눌러보는 게 가장 빠르다.

### 6.2 백엔드 (Spring Boot)

`RestClient` 기준. 타임아웃을 반드시 늘려야 한다. (이 프로젝트는 **Spring Boot 3.5.16 / Java 21**)

```java
// ai/infrastructure/AiServerClient.java  (패키지 규칙: 새 도메인 ai/ 아래 infrastructure)
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;

@Component
public class AiServerClient {

    private final RestClient restClient;

    public AiServerClient(@Value("${ai.base-url}") String baseUrl) {
        // gpt-5 응답이 최대 180초 → 클라이언트는 그보다 길게
        ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.defaults()
                .withConnectTimeout(Duration.ofSeconds(5))
                .withReadTimeout(Duration.ofSeconds(200));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(ClientHttpRequestFactoryBuilder.detect().build(settings))
                .build();
    }

    public ChatCompletionResponse chat(ChatCompletionRequest request) {
        return restClient.post()
                .uri("/ai/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(ChatCompletionResponse.class);
    }
}
```

설정은 이미 두 프로파일에 들어가 있다. 기존 `livekit` / `frontend` 블록과 같은 규칙 — **local 은 기본값을 주고, prod 는 주지 않는다.**

```yaml
# application-local.yml
ai:
  base-url: ${AI_BASE_URL:http://localhost:7777}
```

```yaml
# application-prod.yml — 기본값 없음. docker-compose.prod.yml 이 http://ai:7777 로 주입한다.
ai:
  base-url: ${AI_BASE_URL}
```

`base-url` 에는 **origin 까지만** 넣는다(`/ai` 를 포함하지 않는다). 경로는 호출하는 코드가 붙인다.

| 환경 | `ai.base-url` | 최종 요청 URL |
| --- | --- | --- |
| 로컬 | `http://localhost:7777` | `http://localhost:7777/ai/chat/completions` |
| 운영 | `http://ai:7777` | `http://ai:7777/ai/chat/completions` |

```java
// AI 서버 DTO는 record 로. 필드명은 AI 서버 스키마와 정확히 일치시킨다(camelCase).
public record ChatCompletionRequest(
        String userPrompt,
        Long memberId,
        Long projectId
) {}

public record ChatCompletionResponse(String summary) {}
```

**호출하는 쪽(`application`)에서 지킬 것**

```java
public String askChatbot(Long projectId, Long memberId, String prompt) {
    // 1. 프로젝트 멤버십은 백엔드에서도 먼저 검증한다 (AI 서버 검증에만 의존하지 않는다).
    //    memberId 를 아예 받지 않는 엔드포인트(final-summary 등)는 AI 서버 쪽 검증이
    //    없으므로, 백엔드가 막지 않으면 아무도 막지 않는다.
    if (!projectMemberRepository.existsByProjectIdAndMemberId(projectId, memberId)) {
        throw new AiAccessDeniedException(memberId);   // ai/application/ 에 새로 정의
    }
    // 2. memberId 는 인증 정보에서 온 값만 쓴다. 요청 본문 값은 쓰지 않는다.
    var request = new ChatCompletionRequest(prompt, memberId, projectId, "", "markdown");
    return aiServerClient.chat(request).summary();
}
```

새 예외는 기존 방식대로 `GlobalExceptionHandler` 에 한 줄 등록한다. 쓸 코드는 이미 있는 `COMMON_003`(403, "접근 권한이 없습니다") 이다.

```java
// global/GlobalExceptionHandler.java
@ExceptionHandler(AiAccessDeniedException.class)
public ResponseEntity<ErrorResponse> handleAiAccessDenied(
        AiAccessDeniedException e, HttpServletRequest request
) {
    return build(ErrorCode.COMMON_003, request);
}
```

> **`ErrorCode` 를 import 할 때 주의** — 이 프로젝트에는 같은 이름의 enum이 **두 개** 있다. `GlobalExceptionHandler` 가 쓰는 `com.ssafy.secome.global.ErrorCode` 를 써야 한다. `com.ssafy.secome.global.error.ErrorCode` 는 `CustomException` 전용 별개 enum이며 핸들러에 등록돼 있지 않다. (9절 참고)

> **트랜잭션 주의** — `@Transactional` 안에서 AI 호출(최대 3분)을 감싸면 DB 커넥션을 그만큼 붙잡는다. 위 예시에 `@Transactional` 을 일부러 붙이지 않은 이유다. gpt-5 계열은 **트랜잭션 밖에서 호출**하고, 결과 저장만 별도 트랜잭션으로 처리할 것.

### 6.3 프론트엔드 (Next.js)

프론트는 **AI 서버를 직접 부르지 않는다.** 백엔드 엔드포인트를 호출한다.

```ts
// src/lib/schemas/ai.schema.ts
import { z } from 'zod';

export const chatAnswerSchema = z.object({
  summary: z.string(),
});
export type ChatAnswer = z.infer<typeof chatAnswerSchema>;
```

```ts
// src/actions/ai.ts
'use server';

import { chatAnswerSchema } from '@/lib/schemas/ai.schema';

export async function askChatbot(projectId: number, prompt: string) {
  const res = await fetch(`${process.env.API_BASE_URL}/projects/${projectId}/ai/chat`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ userPrompt: prompt }), // memberId 는 보내지 않는다 — 백엔드가 채운다
    cache: 'no-store',
  });

  if (!res.ok) {
    throw new Error('답변을 만들지 못했습니다. 잠시 후 다시 시도해 주세요.');
  }
  return chatAnswerSchema.parse(await res.json());
}
```

`zod` 는 이미 설치돼 있다(`^4.3.6`). **마크다운 렌더러는 아직 없다** — `react-markdown` 등을 추가해야 한다.

**백엔드 오류 응답 형태** — 프론트가 실제로 받는 건 AI 서버 형식이 아니라 백엔드의 `ErrorResponse` 다.

```json
{
  "timestamp": "2026-07-27T04:12:33.120Z",
  "status": 403,
  "code": "COMMON_003",
  "message": "접근 권한이 없습니다.",
  "path": "/projects/1/ai/chat"
}
```

`code` 로 분기하면 된다. 관련 코드: `COMMON_003`(403 권한 없음), `COMMON_500`(500 서버 오류), `AUTH_001`(401 토큰 만료).

**UI에서 챙길 것**

- 응답 `summary` 는 **마크다운**이다. 그대로 출력하면 `#`, `**` 가 노출된다. 렌더러를 붙이고, LLM 출력이므로 sanitize 할 것.
- 챗봇(mini)은 1~5초 → 일반 로딩 스피너로 충분.
- 회의록 생성(gpt-5)은 **20초~2분** → 스피너로는 부족하다. 낙관적 UI + 폴링, 또는 "생성 중입니다" 상태를 저장하고 완료 알림을 주는 흐름이 필요하다. 스트리밍은 AI 서버가 지원하지 않는다.
- 오류 문구는 원인별로 다르게: AI 생성 실패는 "AI 응답을 받지 못했습니다. 다시 시도해 주세요", `COMMON_003` 은 "이 프로젝트에 접근 권한이 없습니다".
- **챗봇의 권한 오류는 오류로 오지 않는다.** `200` 과 함께 "접근 권한이 없습니다" 라는 답변 텍스트가 온다. 에러 UI로 잡을 수 없고 그냥 챗봇 말풍선으로 표시된다.

---

## 7. 오류 응답

FastAPI 기본 형식이다.

```json
{ "detail": "AI 응답 생성 중 오류가 발생했습니다." }
```

| 코드 | 언제 | `detail` |
| --- | --- | --- |
| `422` | 필수 필드 누락, 타입 불일치 | Pydantic 검증 오류 배열 |
| `502` | 외부 LLM(GMS) 호출 실패, 빈 응답, 임베딩 실패 | `"AI 응답 생성 중 오류가 발생했습니다."` 등 |
| `504` | 챗봇이 도구 호출 5턴을 넘김 | `"정보를 검색하는 데 너무 많은 시간이 소요되어..."` |

**`403` 을 내는 엔드포인트가 없다.** `memberId` 를 받는 것은 이제 `chat/completions` 하나뿐이고(도구 안에서 검증한다), 나머지 여섯은 DB 를 보지 않아 멤버십 검증 자체가 없다. **AI 서버가 막지 않으므로 백엔드가 자기 엔드포인트에서 검증해야 한다.**

**챗봇의 권한 오류는 HTTP 오류가 아니다.** `chat/completions` 에서 권한 없는 데이터를 요청하면 `200` 과 함께 "접근 권한이 없습니다" 라는 **자연어 답변**이 온다. 상태 코드로 판별할 수 없다.

---

## 8. 아직 없는 것

연동 전에 정하거나 만들어야 하는 것들. **AI 서버가 아니라 백엔드 쪽 작업**이다.

### 8.1 STT 대화 기록 저장소가 없다 ← 가장 큰 공백

`utterances` 를 받는 엔드포인트는 `final-summary` 하나인데, 백엔드에 발화를 저장하는 엔티티·테이블이 **없다.** (`transcript`, `stt` 로 검색해 나오는 코드 0건. LiveKit 연결만 존재) **최종 회의록 생성의 유일한 입력이라 이게 없으면 4단계 전체가 막힌다.**

정해야 할 것: STT를 누가 돌리는지(LiveKit 트랙 → 외부 STT? 브라우저 Web Speech API?), 발화를 어디에 쌓는지, 화자 이름을 어떻게 매핑하는지.

### 8.2 문서 본문 조회 API가 없다

`DocumentController` 에 `POST` · `GET`(목록) · `PUT` 이 있지만 **본문을 주는 조회가 없다.** `GET /projects/{projectId}/documents` 의 `DocumentListResponse` 는 `id, category, title, authorId, createdAt` 뿐이고 단건 조회는 아예 없다.

**이제 AI 연동을 막는 차단 요인이다.** `revision-suggest` 가 DB 를 보지 않게 되면서 백엔드가 **문서 본문을 직접 실어 보내야** 하는데, 본문을 꺼낼 API 가 없다. 근거로 쓰는 최종 회의록도 `documents` 에 있으므로 같은 문제다.

`GET /projects/{projectId}/documents/{documentId}` 를 만들어야 한다. 프론트엔드에서도 사용자가 생성된 문서를 열어 보려면 어차피 필요하다.

### 8.3 백엔드 AI 클라이언트가 없다

`backend/` 에 AI 서버를 호출하는 코드가 0건이다. 6.2 를 참고해 `ai/` 도메인 패키지를 새로 만들어야 한다.

### 8.4 프론트엔드 API 레이어가 없다

`src/actions/` 가 비어 있고, 스키마는 `auth.schema.ts` 하나다. 챗봇 UI·회의록 화면 모두 미착수.

### 8.5 ~~운영 배포에 AI 서버가 빠져 있다~~ → 완료

`docker-compose.prod.yml` 에 `ai` 서비스로 편입했다. Jenkins `Deploy` 가 함께 띄우고 `secome-ai` 가 `healthy` 여야 배포 성공으로 판정한다.

**백엔드에서 부를 주소는 `http://ai:7777`** 이다(`app` 서비스에 `AI_BASE_URL` 로 주입되어 있다). 호스트 포트는 열지 않았다 — AI 서버에 인증이 없어 외부에 노출되면 `memberId` 위장이 가능하기 때문이다.

배포 전 **한 번만** 해야 하는 수동 작업이 있다: Jenkins 크리덴셜 `secome-prod-env` 의 `.env` 에 `GMS_KEY` 를 추가할 것. 없으면 compose 가 배포를 즉시 실패시킨다. 자세한 내용은 [`ai/readme.md` 6.3](../readme.md) 참고.

### 8.6 ~~챗봇에 의미 검색이 안 붙어 있다~~ → 완료

`search_documents_semantic` 도구로 붙였다. 문서를 절 단위로 잘라(`document_chunks`) 의미 검색하고, 근거를 `[문서 제목](projects/{projectId}/documents/{documentId})` 마크다운 링크로 답변에 박아 준다. 실제 pgvector + GMS 로 확인했다.

---

## 9. 연동하면서 같이 정리할 백엔드 이슈

AI 연동 코드를 붙이다 보면 반드시 마주치는 기존 문제 두 개. AI 작업과 별개지만 여기서 걸리므로 적어둔다.

### 9.1 `ErrorCode` enum이 두 개다

| 클래스 | 값 | 쓰는 곳 |
| --- | --- | --- |
| `global.ErrorCode` | 25개 (`HttpStatus` + `code` + `message`) | `GlobalExceptionHandler`, `ErrorResponse` — **이게 정식** |
| `global.error.ErrorCode` | 3개 (`int status` + `message`, `code` 필드 없음) | `CustomException` 뿐 |

이름이 같아서 IDE 자동 import가 엉뚱한 쪽을 집어온다. `global.error` 패키지를 정리하고 하나로 합치는 게 좋다.

### 9.2 `CustomException` 이 핸들러에 등록돼 있지 않다 (실제 버그)

`GlobalExceptionHandler` 에 `@ExceptionHandler(CustomException.class)` 가 없다. `CustomException` 을 던지는 곳은 `DocumentService:46` 한 곳인데, 그래서

```
POST /projects/{존재하지 않는 projectId}/documents
→ 의도: 404 COMMON_004
→ 실제: 500
```

가 된다. 핸들러를 추가하거나, 기존 `NotFoundException` 을 던지도록 바꾸면 해결된다. 프론트가 문서 생성 오류를 처리하기 전에 고쳐야 한다.

---

## 부록 · 환경 변수

AI 서버가 읽는 값. 프로젝트 루트 `.env` 에 둔다.

| 변수 | 기본값 | 설명 |
| --- | --- | --- |
| `GMS_KEY` | `""` | **필수.** GMS API 키 |
| `GMS_BASE_URL` | `https://gms.ssafy.io/gmsapi/api.openai.com/v1` | LLM 프록시 |
| `GMS_CHAT_MODEL` | `gpt-4.1-mini` | 경량 모델. 챗봇과 `revision-document` 가 쓴다. **gpt-5 계열을 넣으면 안 된다** (아래 참고) |
| `GMS_SUMMARY_MODEL` | `gpt-5` | 요약/생성 모델. `gpt-5` \| `gpt-5-mini` \| `gpt-5-nano` |
| `GMS_EMBEDDING_MODEL` | `text-embedding-3-small` | 임베딩 모델 |
| `EMBEDDING_DIM` | `1536` | 임베딩 차원. 모델과 반드시 일치해야 한다 |
| `RAG_TOP_K` | `5` | RAG로 붙일 문서 수 |
| `DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USERNAME` / `DB_PASSWORD` | `localhost` / `5432` / `secome` / `secome` / `secome` | 백엔드와 **같은 DB** 를 본다 |

### 모델 교체 시 주의

두 모델 변수는 **요청 형식이 서로 달라서 값을 바꿔 넣으면 안 된다.**

| | `GMS_SUMMARY_MODEL` | `GMS_CHAT_MODEL` |
| --- | --- | --- |
| 역할 필드 | `developer` | `system` |
| `max_tokens` / `temperature` | **보내지 않는다** | 보낸다 |
| 넣을 수 있는 값 | gpt-5 계열 | 그 두 파라미터를 받는 모델 (gpt-4.1 계열 등) |

`GMS_CHAT_MODEL` 에 gpt-5 계열을 넣으면 두 파라미터가 거부되어 **mini 경로(챗봇 · `revision-document`) 전체가 `502`** 로 떨어진다.

`gpt-5` / `gpt-5-mini` / `gpt-5-nano` 는 요청 형식이 동일하고 `json_object` 모드도 셋 다 지원하므로, `GMS_SUMMARY_MODEL` 값만 바꿔 끼우면 코드 수정 없이 교체된다. 개발·테스트 환경에서는 `gpt-5-nano` 를 권장한다 — 토큰 비용이 크게 줄고 응답도 다소 빨라진다.

두 값 모두 **모듈 로드 시 한 번만 읽는다.** 바꿨으면 AI 서버를 재시작해야 반영된다.

> 운영에서는 `docker-compose.prod.yml` 이 `GMS_SUMMARY_MODEL: gpt-5` 를 고정 주입한다. 개발자 로컬 `.env` 의 테스트용 값이 크리덴셜 `.env` 에 섞여 들어와도 덮어쓰기 위함이다. 이 경우 오류가 나지 않고 회의록 품질만 조용히 떨어지므로 발견이 늦는다.

---

AI 서버는 백엔드와 **같은 PostgreSQL** 을 직접 읽는다. 테이블 소유권과 임베딩 동기화 방식은 [1.3](#13-임베딩-동기화-백엔드가-할-일-없음) 을 볼 것.

임베딩은 **GMS API 로만** 만든다. 로컬에 받아둘 모델은 없고, 컨테이너에도 `torch` 가 들어있지 않다. (이유는 `ai/core/config.py` 주석 참고)

`GMS_EMBEDDING_MODEL` 을 바꿔 차원이 달라지면 기존 임베딩과 호환되지 않는다. 바꿀 때는 `EMBEDDING_DIM` 을 함께 고치고 `DROP TABLE document_embeddings` 후 서버를 재기동하면(테이블을 자동 재생성한다) 다음 RAG 호출에서 전체 문서가 다시 임베딩된다.

> 운영에서는 `docker-compose.prod.yml` 이 `EMBEDDING_DIM: "1536"` 을 고정 주입한다. 크리덴셜 `.env` 에 예전 로컬용 값(1024)이 남아 있어도 덮어쓰기 위함이다.
