# Secome AI 서버 API 명세

백엔드(Spring Boot) · 프론트엔드(Next.js) 연동용 문서. **현재 `ai/` 에 구현된 코드 기준**이며, 구현되지 않은 것은 [8. 아직 없는 것](#8-아직-없는-것) 에 따로 적었다.

- **백엔드 담당자** → 1(인증 규약) · 3(타입) · 4(엔드포인트) · 5(호출 순서·데이터 출처) · 6.2(예시 코드) · 8
- **프론트 담당자** → 2(응답 시간) · 6.3(예시 코드) · 7(오류) · 4.1(챗봇 제약)

| 절 | 내용 |
| --- | --- |
| [1](#1-연결-정보) | 연결 정보 · 인증 규약 · **임베딩 동기화(테이블 소유권)** |
| [2](#2-엔드포인트-요약) | 엔드포인트 요약표 |
| [3](#3-공통-타입) | 공통 타입 (`TranscriptInput` 등) |
| [4](#4-엔드포인트-상세) | 엔드포인트 9개 상세 |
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
- 응답 본문의 생성 결과는 대부분 **마크다운 문자열**이다. (예외: `section-summary` 는 평문 1~2문장)
- 스트리밍(SSE) 미지원. 요청-응답 1회.
- **타임아웃**: AI 서버 내부적으로 `gpt-4.1-nano` 60초, `gpt-5` 180초를 기다린다. 백엔드 HTTP 클라이언트 타임아웃은 **200초 이상**으로 잡아야 한다. (기본값 그대로 두면 백엔드가 먼저 끊는다)

### 1.3 임베딩 동기화 (백엔드가 할 일 없음)

RAG 검색을 위해 문서를 벡터로 바꿔 저장하는 일은 **AI 서버가 스스로 한다.** 백엔드는 임베딩 API를 호출할 필요가 없다.

**테이블 소유권**

| 테이블 | 백엔드 | AI 서버 |
| --- | --- | --- |
| `documents`, `meeting`, `meeting_session`, `project`, `project_member` | 읽기·쓰기 | **읽기만** |
| `document_embeddings` | 안 건드림 | 만들고 읽고 쓴다 |

`document_embeddings` 테이블과 `pgvector` 확장은 AI 서버가 기동할 때 자동 생성한다. 마이그레이션 파일이 따로 없다.

**동작 순서**

1. 백엔드가 회의록을 `documents` 에 저장한다. (`POST /projects/{projectId}/documents`, `category: "MEETING_NOTE"`)
2. 이 시점에는 아직 임베딩이 없다. **AI 서버에 알릴 필요 없다.**
3. 이후 RAG 엔드포인트(`session-summary` / `template-recommend` / `finalize`)가 호출되면, 검색 직전에 해당 프로젝트의 문서 중 **임베딩이 없거나 `updated_at` 이 바뀐 것만** 골라 임베딩을 만들고 저장한다.
4. 그다음 벡터 검색을 수행한다.

즉 **저장 → 다음 RAG 호출 시 자동 반영(lazy sync)** 이다. 문서를 수정해도 `updated_at` 이 갱신되므로 다음 호출에서 자동으로 다시 임베딩된다. 변경분이 없으면 임베딩 호출이 0건이라 반복 호출 비용은 없다.

**챗봇(`chat/completions`)은 임베딩을 쓰지도, 만들지도 않는다.** 키워드 검색만 하므로 이 흐름과 무관하다. ([4.1](#41-실시간-챗봇) · [8.7](#87-챗봇에-의미-검색이-안-붙어-있다) 참고)

`pgvector` 확장이 없거나 권한이 부족하면 임베딩 단계를 건너뛰고 **키워드(ILIKE) 검색으로 자동 폴백**한다. 서버는 정상 기동하고 RAG 엔드포인트도 응답하지만, 검색 품질이 떨어진다. 기동 로그에서 `pgvector 스키마 준비 완료` 가 찍히는지 확인할 것.

> **주의 — 첫 호출이 느리다**
> 새 문서가 많이 쌓인 뒤의 **첫 RAG 호출**은 그 문서들을 전부 임베딩할 때까지 기다린다. 임베딩 HTTP 호출의 타임아웃이 60초라 문서가 많으면 여기서 먼저 끊길 수 있고, 통과하더라도 그 뒤에 gpt-5 호출(최대 180초)이 이어진다. **타임아웃 200초로도 부족할 수 있다.**
> 대량 문서를 한 번에 넣는 상황(초기 데이터 이관 등)이라면, 사용자 요청이 아닌 시점에 `template-recommend` 같은 가벼운 RAG 엔드포인트를 한 번 호출해 미리 임베딩을 채워두는 편이 안전하다.

> **한계 — 청킹이 없다**
> 문서 하나당 벡터 하나이고, 임베딩 대상은 본문 **앞 8000자**까지다(`rag_service.py:10`). 프롬프트에 붙일 때는 문서당 2000자로 잘린다. 긴 회의록은 뒷부분이 검색·참조에서 누락된다. 회의록이 길어지면 청킹 도입을 검토해야 한다.

> **문서 삭제** — `documents` 에서 문서를 지우면 `document_embeddings` 에 행이 남는다. 검색 쿼리가 `documents` 와 조인하므로 **검색 결과에 나오지는 않지만**, 쓰이지 않는 행이 쌓인다. 삭제 기능을 만들 때 정리 로직을 함께 넣으면 좋다.

---

## 2. 엔드포인트 요약

| 경로 (`POST`) | 모델 | RAG | `memberId`/`projectId` | 용도 |
| --- | --- | --- | --- | --- |
| `/ai/chat/completions` | gpt-4.1-nano | 키워드 검색 | **필수** | 실시간 챗봇 Q&A |
| `/ai/meetings/section-summary` | gpt-4.1-nano | 없음 | 불필요 | 식순 종료 즉시 요약 |
| `/ai/meetings/section-revision` | gpt-5 | 없음 | 불필요 | 식순 요약 사후 교정 |
| `/ai/meetings/final-summary` | gpt-5 | 없음 | 불필요 | 최종 회의록 생성 |
| `/ai/meetings/session-summary` | gpt-5 | **벡터** | **필수** | 세션 요약 회의록 |
| `/ai/meetings/template-recommend` | gpt-5 | **벡터** | **필수** | 회의 템플릿 추천 |
| `/ai/meetings/finalize` | gpt-5 | **벡터** | **필수** | 최종 회의록 + 문서 갱신안 |
| `/ai/documents/template-recommend` | gpt-5 | 없음 | 불필요 | 맞춤형 문서 템플릿 추천 |
| `/ai/documents/pre-generate` | gpt-5 | 없음 | 불필요 | 사전 서류 일괄 생성 (서류당 1콜, 병렬) |

> **응답 시간 감각** — `gpt-4.1-nano` 는 보통 1~5초, `gpt-5` 는 **20초~2분**이 걸린다. gpt-5 계열은 프론트에서 동기 대기하게 만들면 안 된다. (로딩 상태 + 백그라운드 처리 필요)

---

## 3. 공통 타입

세 엔드포인트 이상에서 재사용되는 객체.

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

```json
{ "title": "로그인 방식 논의", "summary": "구글 소셜 로그인으로 단일화하기로 결정." }
```

**`SectionSummaryData`** — 식순별 요약 1건.

| 필드 | 타입 | 필수 |
| --- | --- | --- |
| `title` | string | O |
| `summary` | string | O |

---

## 4. 엔드포인트 상세

### 4.1 실시간 챗봇

```
POST /ai/chat/completions
```

프로젝트 문서·회의 정보를 DB에서 찾아 답하는 챗봇. LLM이 필요에 따라 DB 조회 도구를 최대 5턴까지 호출한다.

**요청**

```json
{
  "userPrompt": "우리 로그인 정책이 어떻게 돼 있어?",
  "memberId": 1,
  "projectId": 1,
  "context": "",
  "outputFormat": "markdown"
}
```

| 필드 | 타입 | 필수 | 기본값 | 설명 |
| --- | --- | --- | --- | --- |
| `userPrompt` | string | O | — | 사용자 질문 |
| `memberId` | int | O | — | 백엔드가 인증 정보에서 채운다 |
| `projectId` | int | O | — | 현재 보고 있는 프로젝트 |
| `context` | string | X | `""` | 백엔드가 미리 붙여주고 싶은 참고 텍스트. 시스템 프롬프트에 그대로 삽입된다 |
| `outputFormat` | string | X | `"chat"` | 프롬프트에 `"provide the output in {값} format"` 으로 들어간다. `"markdown"` 또는 `"text"` 권장 |
| `currentUrl` | string | X | `""` | **스키마에는 있지만 서버가 쓰지 않는다.** 보내도 무시됨 |

**응답 `200`**

```json
{ "summary": "현재 프로젝트 문서에 따르면 로그인은 구글 소셜 로그인 단일 방식입니다. ..." }
```

**챗봇이 볼 수 있는 것** — LLM에 아래 4개 도구가 붙어 있고, 모두 `memberId` 의 프로젝트 멤버십을 검증한다.

| 도구 | 하는 일 |
| --- | --- |
| `get_project_details` | 프로젝트 정보 + 멤버 목록 + 인터뷰 답변 |
| `get_meeting_info` | 특정 회의(`meeting_id`)의 식순·목표 |
| `search_documents` | `documents` 테이블 제목/본문 **키워드(ILIKE) 검색** → 목록만 (최대 20건) |
| `get_document_content` | 문서 UUID로 본문 전체 |

> **제약 (프론트 문구 작성 시 참고)**
> - **의미 검색이 아니다.** 키워드가 문서에 글자 그대로 있어야 찾는다. "인증 방식"으로 물으면 문서에 "로그인"만 쓰여 있을 때 못 찾는다.
> - **회의 목록을 나열하는 도구가 없다.** "지난주에 무슨 회의 했지?" 류 질문은 답하지 못한다. (`get_meeting_info` 는 `meeting_id` 를 이미 알아야 함)
> - `search_documents` 에 카테고리 필터가 없어 "회의록만" 좁힐 수 없다.
> - 이메일 등 개인정보 조회 도구는 의도적으로 넣지 않았다.

---

### 4.2 식순 즉시 요약

```
POST /ai/meetings/section-summary
```

식순 하나가 끝난 직후 1~2문장으로 빠르게 요약한다. 회의 중 실시간 표시용이라 가벼운 모델(nano)을 쓴다.

**요청**

```json
{
  "sectionTitle": "로그인 방식 논의",
  "transcripts": [
    { "speaker": "김철수", "content": "구글 로그인으로 단일화하죠.", "spokenAt": "10:05" },
    { "speaker": "이영희", "content": "네 동의합니다.", "spokenAt": "10:06" }
  ]
}
```

| 필드 | 타입 | 필수 | 기본값 |
| --- | --- | --- | --- |
| `sectionTitle` | string | O | — |
| `transcripts` | `TranscriptInput[]` | X | `[]` |

**응답 `200`**

```json
{ "summary": "구글 소셜 로그인 단일화에 참석자 전원이 동의했다." }
```

> `memberId`/`projectId` 를 받지 않는다. DB 접근도, 인가 검증도 없는 순수 생성 작업이다. 응답은 **마크다운이 아니라 평문**이다.

---

### 4.3 식순 요약 사후 교정

```
POST /ai/meetings/section-revision
```

회의가 끝나 최종 결론이 정해진 뒤, 회의 중에 급하게 만든 식순 요약이 결론과 모순되면 바로잡는다.

**요청**

```json
{
  "sectionTitle": "로그인 방식 논의",
  "originalSectionSummary": "구글과 카카오 로그인을 모두 검토 중이다.",
  "finalMeetingSummary": "# 최종 회의록\n구글 로그인으로 단일화 확정 ..."
}
```

| 필드 | 타입 | 필수 |
| --- | --- | --- |
| `sectionTitle` | string | O |
| `originalSectionSummary` | string | O |
| `finalMeetingSummary` | string | O |

**응답 `200`**

```json
{ "revisedSummary": "구글 소셜 로그인 단일화로 최종 확정되었다." }
```

---

### 4.4 최종 회의록 생성

```
POST /ai/meetings/final-summary
```

전체 대화 기록을 종합해 최종 회의록을 만든다. **RAG를 쓰지 않는다** — 참고 문서가 필요하면 백엔드가 `referenceDocuments` 로 넣어야 한다. RAG까지 원하면 [4.7 finalize](#47-회의-종료-처리-최종-회의록--문서-갱신안) 를 쓸 것.

**요청**

```json
{
  "meetingTitle": "API 규격 확정 회의",
  "purpose": "로그인 방식 확정",
  "decisionGoal": "소셜 로그인 단일화",
  "sectionSummaries": [
    { "title": "현황 공유", "summary": "기존 자체 로그인의 유지보수 부담을 공유했다." }
  ],
  "transcripts": [
    { "speaker": "김철수", "content": "구글 로그인으로 단일화하죠.", "spokenAt": "10:05" }
  ],
  "referenceDocuments": ["# 요구사항 정의서\n..."]
}
```

| 필드 | 타입 | 필수 | 기본값 |
| --- | --- | --- | --- |
| `meetingTitle` | string | O | — |
| `purpose` | string | X | `""` |
| `decisionGoal` | string | X | `""` |
| `sectionSummaries` | `SectionSummaryData[]` | X | `[]` |
| `transcripts` | `TranscriptInput[]` | X | `[]` |
| `referenceDocuments` | `string[]` | X | `[]` |

**응답 `200`**

```json
{ "finalSummary": "# 최종 회의록\n## 결정 사항\n..." }
```

---

### 4.5 세션 요약 회의록 (RAG)

```
POST /ai/meetings/session-summary
```

세션(식순) 종료 시, 그 세션 대화 + 사전 회의록 + **벡터 검색으로 찾은 프로젝트 문서**를 종합해 제대로 된 세션 회의록을 만든다. 논의 핵심 / 결정 사항 / 후속 작업으로 나눠 정리한다.

**요청**

```json
{
  "memberId": 1,
  "projectId": 1,
  "meetingTitle": "API 규격 확정 회의",
  "sessionTitle": "로그인 방식 논의",
  "transcripts": [
    { "speaker": "김철수", "content": "구글 로그인으로 단일화하죠.", "spokenAt": "10:05" }
  ],
  "preMeetingMinutes": "# 사전 회의록\n..."
}
```

| 필드 | 타입 | 필수 | 기본값 |
| --- | --- | --- | --- |
| `memberId` | int | O | — |
| `projectId` | int | O | — |
| `meetingTitle` | string | O | — |
| `sessionTitle` | string | O | — |
| `transcripts` | `TranscriptInput[]` | X | `[]` |
| `preMeetingMinutes` | string | X | `""` |

**응답 `200`**

```json
{ "sessionSummary": "# 로그인 방식 논의 — 세션 요약\n## 논의 핵심\n..." }
```

관련 문서는 AI 서버가 스스로 찾는다. 백엔드가 문서를 넣어줄 필요 없다.

---

### 4.6 회의 템플릿 추천 (RAG)

```
POST /ai/meetings/template-recommend
```

"이런 회의를 하려는데" 라는 자유 입력 + 프로젝트 핵심 문서를 근거로, 회의 목적 초안 · 시간 배분 식순 · 참고 문서 · 미리 준비할 안건을 제안한다.

**요청**

```json
{
  "memberId": 1,
  "projectId": 1,
  "userInput": "다음 주에 결제 모듈 붙이는 회의를 하려는데 뭘 정해야 할지 모르겠어요."
}
```

| 필드 | 타입 | 필수 |
| --- | --- | --- |
| `memberId` | int | O |
| `projectId` | int | O |
| `userInput` | string | O |

**응답 `200`**

```json
{ "recommendedTemplate": "# 추천 회의 템플릿\n## 회의 목적 초안\n..." }
```

---

### 4.7 회의 종료 처리 (최종 회의록 + 문서 갱신안)

```
POST /ai/meetings/finalize
```

회의 종료 시 **두 가지**를 한 번에 만든다. ① 최종 회의록 ② 이번 결정 때문에 고쳐야 할 기존 문서에 대한 갱신 제안. 저장은 하지 않고 반환만 한다.

**요청**

```json
{
  "memberId": 1,
  "projectId": 1,
  "meetingTitle": "API 규격 확정 회의",
  "sectionSummaries": [
    { "title": "로그인 방식 논의", "summary": "구글 로그인 단일화 확정." }
  ],
  "transcripts": [
    { "speaker": "김철수", "content": "구글 로그인으로 단일화하죠.", "spokenAt": "10:05" }
  ]
}
```

| 필드 | 타입 | 필수 | 기본값 |
| --- | --- | --- | --- |
| `memberId` | int | O | — |
| `projectId` | int | O | — |
| `meetingTitle` | string | O | — |
| `sectionSummaries` | `SectionSummaryData[]` | X | `[]` |
| `transcripts` | `TranscriptInput[]` | X | `[]` |

**응답 `200`**

```json
{
  "meetingTitle": "API 규격 확정 회의",
  "result": "## 최종 회의록\n...\n\n## 문서 갱신 제안\n...",
  "referencedDocuments": [
    { "title": "요구사항 정의서", "category": "SPECIFICATION" }
  ]
}
```

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `meetingTitle` | string | 요청에서 받은 값 그대로 |
| `result` | string | **두 결과물이 한 문자열에 합쳐져 있다.** 아래 주의 참고 |
| `referencedDocuments` | object[] | RAG가 참고한 문서의 `title`, `category`. 프론트에 "참고한 문서" 로 노출하면 좋다 |

> **주의 — `result` 파싱**
> `result` 는 `## 최종 회의록` 과 `## 문서 갱신 제안` 두 섹션을 가진 하나의 마크다운 문자열이다. 백엔드가 헤딩 기준으로 쪼개야 한다. **LLM 출력이라 형식이 100% 보장되지 않는다.** 헤딩을 못 찾으면 통째로 회의록으로 저장하는 폴백을 넣어둘 것.

---

### 4.8 맞춤형 문서 템플릿 추천

```
POST /ai/documents/template-recommend
```

프로젝트 개요만 보고 어떤 서류를 만들면 좋을지 추천한다. **프로젝트 생성 시점 기능이라 RAG 를 쓰지 않는다** — 아직 참조할 기존 문서가 없기 때문에 `memberId` / `projectId` 도 받지 않는다.

**요청**

```json
{
  "projectName": "세컴 회의 비서",
  "description": "회의 음성을 STT로 받아 회의록을 자동 생성하는 협업 툴",
  "projectType": "웹 서비스",
  "teamSize": 6
}
```

| 필드 | 타입 | 필수 | 기본값 | 비고 |
| --- | --- | --- | --- | --- |
| `projectName` | string | O | — | |
| `description` | string | X | `""` | |
| `projectType` | string | X | `""` | 자유 문자열. enum 아님 |
| `teamSize` | integer | X | `null` | |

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

- **`title` 은 아래 14종 중 하나로 보장된다.** 프롬프트로 목록을 고정하고, 서버가 목록 밖 제목을 걸러낸다. 그대로 `pre-generate` 의 `documents[].title` 로 넘기면 된다. (`pre-generate` 는 목록 밖 제목도 받지만, **추천은 큐레이션된 14종에서만 한다.**)
- **개수는 고정이 아니다.** 각 3~5개를 요청하지만 LLM 판단이라 달라질 수 있다. 실측 `5+5`, `5+4`.
- `description` 은 한 문장 60자 이내(실측 평균 31자, 최대 38자). 프롬프트 제약이라 100% 보장은 아니다.

**카탈로그 14종** (`ai/services/ai_service.py` 의 `DOCUMENT_TEMPLATE_CATALOG`)

> 프로젝트 기획서 · 요구사항 명세서 · 기능 명세서 · 사용자 스토리 정의서 · UX/UI 설계서 · 시스템 아키텍처 설계서 · API 명세서 · 데이터베이스 설계서(ERD) · 테스트 계획서 · 개발 일정 및 역할 분담표 · 코딩 컨벤션 문서 · 배포 및 운영 가이드 · 보안·개인정보 처리 계획서 · 위험 관리 계획서

여기에 `사전 회의록` 을 더한 15종이 `pre-generate` 에서 **전용 목차를 갖는** 서류다. (사전 회의록은 백엔드가 항상 포함시키므로 추천 대상에서 뺐다)

---

### 4.9 사전 서류 일괄 생성

```
POST /ai/documents/pre-generate
```

프로젝트 정보와 만들 서류 목록을 받아 서류를 전부 생성한다. 인증 없음, RAG 미사용.

**서류 한 건당 gpt-5 를 따로 호출한다.** 한 응답에 여러 서류를 몰아 넣으면 모델이 출력 분량을
스스로 배분해 뒤쪽 서류가 목차만 남은 껍데기가 되기 때문이다. 호출은 병렬(동시 5건)이라
전체 소요 시간은 가장 느린 한 건에 수렴한다.

**요청**

```json
{
  "projectName": "세컴 회의 비서",
  "description": "회의 음성을 STT로 받아 식순별 요약과 최종 회의록을 자동 생성하는 협업 툴",
  "projectType": "웹 서비스",
  "teamSize": 6,
  "documents": [
    { "title": "사전 회의록", "description": "첫 회의 준비 가이드" },
    { "title": "요구사항 명세서", "description": "STT·요약·RAG 기능/비기능 요구사항" },
    { "title": "외부 STT API 조사 보고서", "description": "후보 벤더 비교와 선정 근거" }
  ]
}
```

| 필드 | 타입 | 필수 | 기본값 |
| --- | --- | --- | --- |
| `projectName` | string | O | — |
| `description` | string | X | `""` |
| `projectType` | string | X | `""` |
| `teamSize` | integer | X | `null` |
| `documents` | `PreMeetingDocumentInput[]` | O | `[]` (비면 422) |

프로젝트 정보 네 개는 **모든 서류**에 공통으로 들어간다. 값이 있는 것만 프롬프트에 붙으므로
`projectName` 만 보내도 동작하지만, 채울수록 결과가 프로젝트에 맞게 나온다.

**`PreMeetingDocumentInput`** — 생성할 서류 1건.

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `title` | string | O | **자유 문자열.** 유저가 직접 입력한 서류명도 그대로 받는다 |
| `description` | string | X | 이 문서에 담을 내용 한 줄. 프롬프트에 반영된다 |

**AI 서버는 문서 ID 를 받지 않는다.** 결과는 요청 `documents` 배열에서의 위치(`index`)로 돌려준다.
백엔드는 **생성에 성공한 것만 INSERT** 하면 된다. 빈 content 로 row 를 미리 만들 필요가 없다.

#### `title` 처리 방식

제목을 제한하지 않는다. 다만 **아는 서류인지에 따라 생성 방식이 다르다.**

| | 아는 서류 (아래 15종) | 그 외 |
| --- | --- | --- |
| 목차 | 서류별 **큐레이션된 전용 목차** 사용 | LLM 이 제목을 보고 스스로 구성 |
| 응답 `title` | **표준 표기로 정규화**되어 돌아옴 | 유저가 적은 그대로 |
| 품질 | 일정함 | 제목이 명확할수록 좋아짐 |

> **아는 서류 15종** — 사전 회의록 · 프로젝트 기획서 · 요구사항 명세서 · 기능 명세서 · 사용자 스토리 정의서 · UX/UI 설계서 · 시스템 아키텍처 설계서 · API 명세서 · 데이터베이스 설계서(ERD) · 테스트 계획서 · 개발 일정 및 역할 분담표 · 코딩 컨벤션 문서 · 배포 및 운영 가이드 · 보안·개인정보 처리 계획서 · 위험 관리 계획서
>
> 목차 정의는 `ai/services/ai_service.py` 의 `DOCUMENT_OUTLINES` 에 있다.

`사전 회의록` 을 뺀 14종이 [4.8 문서 템플릿 추천](#48-맞춤형-문서-템플릿-추천) 의 결과와 같다.
추천에서 고른 것과 유저가 직접 적은 것을 섞어 보내도 된다.

정규화는 공백과 중점을 무시한다. `"프로젝트기획서"`, `"UX / UI 설계서"`, `"보안 · 개인정보 처리 계획서"`
는 전부 15종으로 인식되어 표준 표기로 돌아온다. **요청에 보낸 문자열과 응답 `title` 이 다를 수 있다.**

> **오타가 그대로 문서가 된다.** 목록 밖 제목을 거절하지 않으므로 `"요구사항 명세써"` 를 보내면
> 조용히 생성된다(100초 + 비용). 프론트에서 **추천 목록으로 고른 제목은 편집 못 하게 막는 편이 안전하다.**
> 직접 입력 칸은 유저가 자기 글자를 보므로 괜찮다.

**응답 `200`**

```json
{
  "documents": [
    { "index": 0, "title": "사전 회의록", "content": "# 사전 회의록
## 1) 이 회의에서 정해야 할 목적과 의결 목표 제안
..." },
    { "index": 1, "title": "요구사항 명세서", "content": "# 요구사항 명세서
..." },
    { "index": 2, "title": "외부 STT API 조사 보고서", "content": "# 외부 STT API 조사 보고서
## 1. 문서 개요
..." }
  ],
  "failedIndexes": []
}
```

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `documents[].index` | int | **요청 `documents` 배열에서의 위치(0-based)** |
| `documents[].title` | string | 아는 서류는 표준 표기, 그 외는 요청한 제목 그대로 |
| `documents[].content` | string | 마크다운 본문. `# {title}` 로 시작한다 |
| `failedIndexes` | int[] | 생성에 실패한 서류의 요청 인덱스 |

**응답 순서에 기대지 말고 `index` 로 짝을 맞출 것.** 부분 실패하면 응답 배열이 요청보다 짧아진다.
5건 중 2·3번이 실패하면 이렇게 온다.

```json
{
  "documents": [
    { "index": 0, "title": "사전 회의록", "content": "..." },
    { "index": 1, "title": "프로젝트 기획서", "content": "..." },
    { "index": 4, "title": "API 명세서", "content": "..." }
  ],
  "failedIndexes": [2, 3]
}
```

마지막 원소는 세 번째로 왔지만 `index: 4` 다. 순서로 짐작하면 엉뚱한 서류에 붙는다.

**개별 서류의 LLM 실패는 502 가 아니라 200 이다.** GMS 호출이 죽어도 그 서류만 `failedIndexes` 로
빠지고 나머지는 정상 반환된다. 전부 실패하면 `documents: []` 에 모든 인덱스가 담긴 200 이 온다.
백엔드는 **`failedIndexes` 가 비었는지 반드시 확인**해야 한다.

재시도는 실패한 인덱스의 요청 항목만 다시 담아 같은 API 를 호출한다.
(인덱스는 새 요청 기준으로 0부터 다시 매겨진다)

**`422`**

| 상황 | `detail` |
| --- | --- |
| `documents` 가 빈 배열 | `생성할 서류가 없습니다.` |
| `title` 이 비었거나 공백뿐 | `서류 제목이 비어 있습니다: index 0` |
| 같은 서류 중복 | `같은 서류가 여러 번 요청됐습니다: 회의운영규칙` |

검증 순서는 Pydantic → 빈 배열 → 빈 제목 → 중복.

중복은 **정규화 키로 판정**한다. `"회의 운영 규칙"` 과 `"회의운영규칙"` 처럼 카탈로그 밖 제목끼리도
표기만 다르면 같은 서류로 보고 막는다.

**성능**

| 항목 | 값 |
| --- | --- |
| 동시 호출 | 5건 (`PRE_GENERATE_CONCURRENCY`) |
| 실측 | 2건 79초 / 3건 105초 · 123초 |
| 서류당 분량 | 3,500~15,000자 |

**백엔드 HTTP 타임아웃은 최소 180초, 여유 있게 240초.** 서류를 10개 고르면 5+5 로 나눠 돌아
200초대가 된다.

---

## 5. 회의 라이프사이클 — 언제 무엇을 부르나

실제 호출 순서. 괄호 안은 그 단계에서 쓰는 백엔드 API.

**1단계 · 회의 준비** — 사용자가 회의 주제를 입력하면 `template-recommend` 로 식순 초안을 받는다. 사용자가 확정하면 `PUT /meetings/{meetingId}/sessions` 로 저장.

**2단계 · 회의 시작 전** — 만들 서류를 정한다. `documents/template-recommend` 로 프로젝트에 맞는 서류를 추천받아 사용자가 고르고(직접 입력도 가능), 사전 회의록을 앞에 붙여 `pre-generate` 를 호출한다. **응답의 `index` 로 요청과 짝을 맞춰 성공한 서류만 `documents` 에 저장한다.** `pre-generate` 는 프로젝트 정보만 받으므로 회의·식순 정보를 모을 필요가 없다.

**3단계 · 세션 종료** — 둘 중 하나를 고른다.
- 회의 중 실시간 표시용 → `section-summary` (nano, 수 초)
- 세션별 정식 회의록 → `session-summary` (gpt-5+RAG, 수십 초)

**4단계 · 회의 종료** — `finalize` 호출(권장). 참고 문서를 백엔드가 직접 지정하고 싶으면 `final-summary` 를 쓴다. 결과를 `POST /projects/{projectId}/documents` 에 `category: "MEETING_NOTE"`, `meetingId` 를 넣어 저장. 저장한 회의록은 **다음 RAG 호출 때 AI 서버가 자동으로 임베딩**하므로 추가 호출이 필요 없다. ([1.3](#13-임베딩-동기화-백엔드가-할-일-없음))

**5단계 · 사후 정리** — 3단계에서 만든 즉시 요약이 최종 결론과 어긋나면 `section-revision` 으로 교정.

**상시** — 사용자가 챗봇 창을 열면 `chat/completions`.

### 백엔드 데이터 출처 매핑

AI 요청 필드를 어디서 가져오는지.

| AI 요청 필드 | 출처 |
| --- | --- |
| `memberId` | `@AuthenticationPrincipal Long memberId` |
| `projectId` | 경로 변수 / 회의의 `Meeting.projectId` |
| `projectName` / `description` | `Project.projectName` / `Project.description` |
| `projectType` / `teamSize` | **`Project` 에 없는 값이다.** 사용자 입력을 프론트가 그대로 넘긴다 |
| `meetingTitle` | `Meeting.title` — `final-summary` / `session-summary` / `finalize` 전용 |
| `sessionTitle` | `Session.topic` |
| `referenceDocuments[]` | `MeetingReferenceDocument.documentId` → `Document.content` — `final-summary` 전용 **(조회 API 없음, 8절 참고)** |
| `transcripts[]` | **소스 없음 (8절 참고)** |
| `sectionSummaries[]` | 3단계에서 받은 요약을 백엔드가 저장해 둔 것 **(저장소 없음, 8절 참고)** |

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
    "projectId": 1,
    "outputFormat": "markdown"
  }'

# 최종 회의록 (gpt-5 — 최대 3분 걸릴 수 있으므로 --max-time 을 넉넉히)
curl -X POST http://localhost:7777/ai/meetings/final-summary \
  -H "Content-Type: application/json" \
  --max-time 200 \
  -d '{
    "meetingTitle": "API 규격 확정 회의",
    "purpose": "로그인 방식 확정",
    "transcripts": [
      {"speaker": "김철수", "content": "구글 로그인으로 단일화하죠.", "spokenAt": "10:05"}
    ]
  }'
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
        Long projectId,
        String context,
        String outputFormat
) {}

public record ChatCompletionResponse(String summary) {}
```

**호출하는 쪽(`application`)에서 지킬 것**

```java
public String askChatbot(Long projectId, Long memberId, String prompt) {
    // 1. 프로젝트 멤버십은 백엔드에서도 먼저 검증한다 (AI 서버 검증에만 의존하지 않는다).
    //    7절 참고 — AI 서버는 비멤버 요청에 403 이 아니라 500 을 돌려주므로,
    //    여기서 걸러서 그 상황 자체를 만들지 않는 게 현재 대응책이다.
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
- 챗봇(nano)은 1~5초 → 일반 로딩 스피너로 충분.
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
| `500` | 아래 경우 | — |

**`500` 이 나는 경우 (알아둬야 함)**

**RAG 엔드포인트에 비멤버가 요청** — `session-summary` / `template-recommend` / `finalize` 에서 `memberId` 가 해당 프로젝트 멤버가 아니면, 내부 `AuthorizationError` 가 HTTP 예외로 변환되지 않아 **`403` 이 아니라 `500`** 이 나간다. 백엔드가 호출 전에 멤버십을 검증해 이 상황 자체를 만들지 않는 게 현재 대응책이다.

**챗봇의 권한 오류는 HTTP 오류가 아니다.** `chat/completions` 에서 권한 없는 데이터를 요청하면 `200` 과 함께 "접근 권한이 없습니다" 라는 **자연어 답변**이 온다. 상태 코드로 판별할 수 없다.

---

## 8. 아직 없는 것

연동 전에 정하거나 만들어야 하는 것들. **AI 서버가 아니라 백엔드 쪽 작업**이다.

### 8.1 STT 대화 기록 저장소가 없다 ← 가장 큰 공백

`transcripts` 를 요구하는 엔드포인트가 6개인데, 백엔드에 발화를 저장하는 엔티티·테이블이 **없다.** (`transcript`, `stt` 로 검색해 나오는 코드 0건. LiveKit 연결만 존재)

정해야 할 것: STT를 누가 돌리는지(LiveKit 트랙 → 외부 STT? 브라우저 Web Speech API?), 발화를 어디에 쌓는지, 화자 이름을 어떻게 매핑하는지.

### 8.2 문서 본문 조회 API가 없다

`DocumentController` 에 `POST` · `GET`(목록) · `PUT` 이 있지만 **본문을 주는 조회가 없다.** `GET /projects/{projectId}/documents` 의 `DocumentListResponse` 는 `id, category, title, authorId, createdAt` 뿐이고 단건 조회는 아예 없다.

`final-summary` 의 `referenceDocuments` 는 **본문 텍스트** 배열이라 백엔드가 본문을 읽어올 수단이 필요하다. `GET /projects/{projectId}/documents/{documentId}` 가 있어야 한다.

`pre-generate` 는 이 필드를 **더 이상 받지 않는다.** 채울 방법이 없는 필드였고, 애초에 아직 문서가 없는 시점에 부르는 API 라서 뺐다.

### 8.3 식순 요약을 저장할 곳이 없다

`final-summary` / `finalize` 의 `sectionSummaries` 는 3단계에서 만든 요약을 다시 넣는 구조인데, 그 요약을 담아둘 컬럼·테이블이 없다. `Session` 에 `summary` 컬럼을 추가하는 것이 가장 단순하다.

### 8.4 백엔드 AI 클라이언트가 없다

`backend/` 에 AI 서버를 호출하는 코드가 0건이다. 6.2 를 참고해 `ai/` 도메인 패키지를 새로 만들어야 한다.

### 8.5 프론트엔드 API 레이어가 없다

`src/actions/` 가 비어 있고, 스키마는 `auth.schema.ts` 하나다. 챗봇 UI·회의록 화면 모두 미착수.

### 8.6 ~~운영 배포에 AI 서버가 빠져 있다~~ → 완료

`docker-compose.prod.yml` 에 `ai` 서비스로 편입했다. Jenkins `Deploy` 가 함께 띄우고 `secome-ai` 가 `healthy` 여야 배포 성공으로 판정한다.

**백엔드에서 부를 주소는 `http://ai:7777`** 이다(`app` 서비스에 `AI_BASE_URL` 로 주입되어 있다). 호스트 포트는 열지 않았다 — AI 서버에 인증이 없어 외부에 노출되면 `memberId` 위장이 가능하기 때문이다.

배포 전 **한 번만** 해야 하는 수동 작업이 있다: Jenkins 크리덴셜 `secome-prod-env` 의 `.env` 에 `GMS_KEY` 를 추가할 것. 없으면 compose 가 배포를 즉시 실패시킨다. 자세한 내용은 [`ai/readme.md` 6.3](../readme.md) 참고.

### 8.7 챗봇에 의미 검색이 안 붙어 있다

벡터 검색(`rag_service.retrieve_context`)은 구현돼 있지만 챗봇 도구 목록에는 없다. 챗봇은 키워드 검색만 쓴다. 도구로 노출하면 "관련 회의록 찾아줘" 류 질문이 실제로 동작한다. (AI 서버 쪽 작업, 소규모)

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
| `GMS_CHAT_MODEL` | `gpt-4.1-nano` | 경량 모델 |
| `GMS_SUMMARY_MODEL` | `gpt-5` | 요약/생성 모델 |
| `GMS_EMBEDDING_MODEL` | `text-embedding-3-small` | 임베딩 모델 |
| `EMBEDDING_DIM` | `1536` | 임베딩 차원. 모델과 반드시 일치해야 한다 |
| `RAG_TOP_K` | `5` | RAG로 붙일 문서 수 |
| `ENABLE_TEST_UI` | `false` | 브라우저 테스트 UI. 운영에서는 켜지 말 것 |
| `DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USERNAME` / `DB_PASSWORD` | `localhost` / `5432` / `secome` / `secome` / `secome` | 백엔드와 **같은 DB** 를 본다 |

AI 서버는 백엔드와 **같은 PostgreSQL** 을 직접 읽는다. 테이블 소유권과 임베딩 동기화 방식은 [1.3](#13-임베딩-동기화-백엔드가-할-일-없음) 을 볼 것.

임베딩은 **GMS API 로만** 만든다. 로컬에 받아둘 모델은 없고, 컨테이너에도 `torch` 가 들어있지 않다. (이유는 `ai/core/config.py` 주석 참고)

`GMS_EMBEDDING_MODEL` 을 바꿔 차원이 달라지면 기존 임베딩과 호환되지 않는다. 바꿀 때는 `EMBEDDING_DIM` 을 함께 고치고 `DROP TABLE document_embeddings` 후 서버를 재기동하면(테이블을 자동 재생성한다) 다음 RAG 호출에서 전체 문서가 다시 임베딩된다.

> 운영에서는 `docker-compose.prod.yml` 이 `EMBEDDING_DIM: "1536"` 을 고정 주입한다. 크리덴셜 `.env` 에 예전 로컬용 값(1024)이 남아 있어도 덮어쓰기 위함이다. 차원이 어긋나면 insert 가 깨지는데, 그 예외를 `retrieve_context` 가 잡아 **에러 없이 키워드 검색으로 폴백**하므로 발견이 늦는다.
