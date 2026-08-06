# 프로젝트 연혁 — 기능 방향 확정 + 데이터 상황 + 시간 재배치 계획

- 작성일: 2026-08-06
- 선행 문서: `feature-ideation-document-corpus.md` (아이디어 단계), `backend/2026-08-05-final-presentation-spec.md`
- 상태: **방향 확정.** 시간 재배치는 미실행 — 이 문서의 3장을 다음 세션에서 수행한다.
- 이 문서를 쓰는 시점에 DB 는 **읽기만** 했다. 아무것도 바꾸지 않았다.

---

## 1. 무엇을 만들기로 했나

### 기능: 프로젝트 연혁

주 단위로 프로젝트의 흐름을 한 축에 세운다. **과거는 요약, 미래는 제안.**

```
 ○  6주차   8/17 – 8/23   (점선·흐림)   추정 · 근거 얕음
 ○  5주차   8/10 – 8/16   (실선·연함)   제안 3건
 ●  4주차   8/3  – 8/9    (진하게)      진행 중 · 결정 2 · 문서 5
 ●  3주차   7/27 – 8/2                  결정 3 · 문서 7 · 미결 3 ↓1
 ●  2주차   7/20 – 7/26                 결정 2 · 문서 4
 ●  1주차   7/13 – 7/19                 프로젝트 시작 · 문서 3건
```

- **대시보드 위젯**: 가로 3칸 `차주 · 금주 · 전주`. 금주가 가운데.
- **연혁 페이지**: 세로 전체. 미래 2주 + 과거 전부. 스크롤.
- 각 칸은 접혀 있고, 펼치면 결정·문서변경·미결이 **한 줄씩**. 누르면 근거 회의록/문서로 점프.

### 설계 원칙 3가지

1. **읽는 글이 아니라 훑는 뷰다.** 마크다운 리포트 본문을 저장하지 않는다. 각 주를 한 줄로 요약하는 `headline` 과 한 줄짜리 항목 배열만 저장한다. 안 읽히는 문서를 하나 더 만드는 건 이 제품의 문제 정의와 모순된다.
2. **"예측"이 아니라 "제안"이다.** 예측은 검증 가능한 주장이라 틀리면 죽는다. 제안은 사람이 판단한다 — 발표 기획서 p33 "AI 가 쓰고, 결정은 사람이 합니다" 와 같은 규칙. **근거 없는 제안은 만들지 않는다.**
3. **확신도를 눈에 보이게 한다.** 차주는 진하게, 2주 후는 흐리게. "여기부터는 추측"이 보이는 게 신뢰를 번다.

### 킬러: 제안 채점

다음 주가 되면 지난주에 한 제안이 실제로 처리됐는지 서비스가 스스로 대조한다.

> 지난주 제안 3건 중 **2건 처리됨**

"AI 가 제안만 하고 끝"이 아니라 자기 적중을 기록한다. 추가 구현은 거의 없다 — 미결 대조 메커니즘을 그대로 쓴다.

### 스키마 초안

```
project_timeline_entries
  project_id, period_start          ← UNIQUE (project_id, period_start, kind)
  kind                              ← ACTUAL | FORECAST
  confidence                        ← FORECAST 전용: HIGH(차주) | LOW(2주 후)
  headline                          ← 그 주를 한 줄로. 연혁의 본체
  decisions[]                       ← 한 줄 + 근거 meeting_id
  changed_docs[]                    ← 문서 제목 + 변경 한 줄 + document_id
  open_issues[]                     ← 한 줄 + 몇 주째
  resolved[]                        ← 지난주 미결 중 해결된 것
  meeting_count / decision_count / applied_revision_count / open_issue_count
  generated_at
```

`kind` 를 유니크 키에 넣는 이유: **같은 주에 대해 FORECAST 행과 나중에 생긴 ACTUAL 행이 공존해야** 제안 채점이 된다. 제안이 덮이지 않고 남는다.

### 생성 방식

LLM **호출 1회**에 전부 담는다. 별도 파이프라인이 아니라 응답 스키마가 넓어질 뿐이다.

입력:
- 그 주 회의록 (`meeting_minutes`)
- 그 주 적용된 갱신 (`document_revision_suggestions WHERE status='APPLIED'`)
- 그 주 문서 생성 (`documents.created_at`)
- **지난주 연혁 항목** ← 미결 전환·제안 채점의 근거

출력: headline · 결정 · 문서변경 · 미결(신규/해결) · 차주 제안 · 2주 후 제안 · 지난주 제안 채점

### 단계

1. 연혁 항목 생성 API + 1주 생성
2. **스케줄러 + Web Push** (월요일 아침 알림) — 부가 기능이 아니라 이 기능이 성립하는 조건. 문서는 열어야 읽히지만 알림은 안 열어도 읽힌다. 인프라는 이미 있다 (`notification/`, `MeetingNotificationScheduler`)
3. 연혁 화면 + 대시보드 위젯

### 탈락한 후보

| 후보 | 이유 |
|---|---|
| 결정 원장 (decisions 테이블) | 소비처가 연혁 하나뿐이라 정규화가 순손실. 리포트 본문에 흡수 |
| 주간 리포트 (마크다운 본문) | 안 읽히는 문서를 하나 더 만드는 셈 |
| 문서 모순/drift 탐지 | 임팩트 최고지만 오탐 시 발표 중 사고. 여력 되면 4단계 |
| 원페이저 | 한 번 쓰고 마는 기능. 연혁이 서면 거의 공짜로 얹힘 |

### 발표에서

> 기능 표지: **프로젝트 연혁** / "N주가 한 화면에. **사람이 쓴 글자는 0자입니다.**"

`깃 로그 아니냐` 질문의 답: 깃 로그는 사람이 커밋 메시지를 쓴다. 이 연혁의 원료는 **말**이다. 회의 발화 → 전사 → 회의록 → 결정 → 문서 변경.

> **"이건 데모 데이터가 아닙니다. 저희가 이 서비스로 이 서비스를 만들면서 쌓인 N주입니다."**

---

## 2. 데이터 상황 (로컬 DB 실측, 2026-08-06)

### 2.1 쓸 수 있는 프로젝트는 9번 하나

| id | 이름 | 문서 | 회의 | 회의록 | 갱신 | 멤버 |
|---|---|---|---|---|---|---|
| **9** | **쇼핑몰** | **12** | **9** | **3** | **18** | **7** |
| 12 | 기부니 좋았쓰 | 6 | 1 | 0 | 0 | 7 |
| 14 | guitar-master | 6 | 1 | 0 | 0 | 2 |
| 7·8·10·11·13 | — | 0~2 | 0~1 | 0 | 0 | 1~2 |

12·14 는 회의록이 0 이라 연혁이 안 선다. **데모는 9번 단일 프로젝트.**

> 부수 발견: `meeting_minutes` id=1 이 `project_id=1` 을 가리키는데 `project` 테이블엔 7번부터만 있다. 삭제된 프로젝트의 고아 행이다. **연혁 쿼리에 `project_id` 필터가 없으면 딸려 들어온다.**

### 2.2 시간축이 문제다 — 전부 이틀에 몰려 있다

```
문서 생성    8/4 ███ 3      8/5 █████████ 9
문서 수정                   8/5 ████████████ 12
회의 시작    8/4 ████ 4     8/5 █████ 5
회의록                      8/5 ███ 3
갱신 제안                   8/5 ██████████████████ 18
```

회의록 3건의 생성 시각은 **02:07 → 03:33 → 07:08**, 5시간 안이다. 주 단위로 버킷하면 **칸 1개**라 연혁이 성립하지 않는다. 이게 유일한 문제이고, 3장이 그 해법이다.

### 2.3 좋은 소식 ① — 회의록이 이미 구조화돼 있다

스키마에 컬럼이 없을 뿐, AI 가 생성한 마크다운 본문 안에 결정·근거·액션아이템·미결이 **전부 이미 있다.**

```
## 결정 사항
- 반품 기한을 **30일**로 확대. 근거: 협상 중 브랜드 요구, 상품수 40% 비중, 고객 설문 결과.
- 환불은 **회수·검수 완료 후 실행**. 이상 시 환불 보류 및 CS 확인 절차 전환.

## 액션 아이템
| 담당 | 할 일 | 기한 | 상태 |
| MD님 | 반품 정책서에 검수 기준 작성 및 게시 | 오늘 안에 | 대기 |
| 담당 미정 | 갱신된 30일 반품 정책을 브랜드 3곳에 재공지 | 미정 | 대기 |

## 보류 / 다음 회의 안건
- 브랜드 3곳 재공지 담당 지정 필요
```

전사 원문(983 발화)이 아니라 정제된 2~3천 자 요약에서 뽑는 것이라 **LLM 호출이 싸고 정확도도 높다.**

**그리고 `보류 / 다음 회의 안건` 과 `담당 미정` 액션아이템이 곧 미래 칸의 원료다.** 제안을 지어낼 필요가 없다.

단, **섹션 이름이 회의마다 다르다:**

| 회의록 | 결정 | 액션 | 미결 |
|---|---|---|---|
| 2 (1차) | `## 3. 결정 사항` | `## 4. 액션 아이템` | `## 6. 차기 회의` |
| 3 (2차) | 없음 (`목표`/`역할 분담`/`마일스톤`) | `## 액션 아이템` | 없음 |
| 6 (3차) | `## 결정 사항` | `## 액션 아이템` | `## 보류 / 다음 회의 안건` |

→ **정규식 파싱 불가, LLM 추출 필수.** 어차피 LLM 을 쓸 계획이라 비용 증가는 없다.
→ 근본 해법은 AI 서버 `final-summary` 프롬프트에 섹션 고정. **별건으로 분리.**

### 2.4 좋은 소식 ② — 3개 회의가 이미 서사다

| 회의 | 제목 | 시작 | 회의록 | 갱신 | 적용 |
|---|---|---|---|---|---|
| 11 | 프로젝트 초기 기획 및 브레인스토밍 | 8/5 01:50 | 2,841자 | 6 | **0** |
| 13 | 2차 회의 (기능 정의 PRD 및 역할 분담 R&R) | 8/5 02:25 | 3,264자 | 8 | **4** |
| 15 | 3차 회의 (운영 정책 변경 및 관련 문서 갱신) | 8/5 06:45 | 2,088자 | 4 | **4** |

`기획 → 기능정의 → 정책변경`. 적용 건수가 0 → 4 → 4 로 올라가는 것도 "팀이 서비스에 익숙해지는 곡선"으로 읽혀 자연스럽다.

### 2.5 실제 시간 순서 (재배치의 입력)

```
8/4 05:11   프로젝트 9 생성
8/4 08:10   문서 3건  (요구사항 명세서 · ShopEasy 서비스 기획서 · 기능 명세서)
8/4 08:17~08:32   회의 6·7·8·9  ← 회의록 없음 (테스트/중복)
────────────────────────────────────────────────
8/5 01:50   회의 11 시작
8/5 02:07   회의록 2 생성
8/5 02:08~02:16   갱신 6건 (적용 0)
────────────────────────────────────────────────
8/5 02:25   회의 13 시작   (+ 회의 12 중복 생성, 미종료)
8/5 02:37~02:41   문서 4건 (브랜드 컨셉 · 타겟 페르소나 · 카테고리 체계 · 프론트엔드 검토서)
8/5 03:33   회의록 3 생성
8/5 03:34~03:36   갱신 8건 (적용 4)
────────────────────────────────────────────────
8/5 06:45   회의 15 시작
8/5 06:55~06:58   문서 5건 (배송·반품 정책서 · 이벤트 · KPI · 스프린트1 · 엑셀 양식)
8/5 07:00   회의 5 "발표 준비" 시작 (미종료, 회의록 없음)
8/5 07:08   회의록 6 생성
8/5 07:09   갱신 4건 (적용 4)
```

**문서 생성이 이미 회의 사이사이에 놓여 있다.** 구간 단위로 밀기만 하면 각 주차에 자연스럽게 붙는다.

### 2.6 문서 12건과 갱신 이력의 대응

| 문서 | 생성 | 갱신 횟수 | 첫 갱신 |
|---|---|---|---|
| 쇼핑몰 요구사항 명세서 | 8/4 08:10 | 7 | 8/5 02:08 |
| ShopEasy 서비스 기획서 | 8/4 08:10 | 3 | 8/5 02:08 |
| 쇼핑몰 기능 명세서 | 8/4 08:11 | 3 | 8/5 03:34 |
| ShopEasy 상품 카테고리 체계 및 속성 스키마 | 8/5 02:40 | 2 | 8/5 03:34 |
| ShopEasy 프론트엔드 기술 검토서 | 8/5 02:41 | 2 | 8/5 03:34 |
| ShopEasy 배송 및 반품 운영 정책서 | 8/5 06:55 | 1 | 8/5 07:09 |
| 브랜드 컨셉 / 타겟 페르소나 / 이벤트 / KPI / 스프린트1 / 엑셀 양식 | — | 0 | — |

**모든 문서의 생성이 자기 첫 갱신보다 앞선다.** 구간 offset 방식이 이 순서를 깨지 않는지가 재배치의 핵심 검증 항목이다.

---

## 3. 시간 재배치 계획

### 3.1 목표 배치

오늘 **2026-08-06 (목)**, 주 시작은 월요일(`date_trunc('week')` 기준).

| 주차 | 범위 | 들어갈 것 | 원본 구간 | offset |
|---|---|---|---|---|
| **1주차** | 7/13 ~ 7/19 | 프로젝트 생성 · 초기 문서 3건 · 초기 회의 4건 | `~ 8/4 23:59` | **-21일** |
| **2주차** | 7/20 ~ 7/26 | 회의 11 + 회의록 + 갱신 6 | `8/5 00:00 ~ 02:20` | **-14일** |
| **3주차** | 7/27 ~ 8/2 | 회의 13 + 회의록 + 문서 4건 + 갱신 8 | `8/5 02:20 ~ 06:40` | **-7일** |
| **4주차** | 8/3 ~ 8/9 **(이번 주)** | 회의 15 + 회의록 + 문서 5건 + 갱신 4 | `8/5 06:40 ~` | **0일** |
| 5주차 | 8/10 ~ 8/16 | [제안] | — | — |
| 6주차 | 8/17 ~ 8/23 | [제안·흐림] | — | — |

과거 3칸 + 현재 1칸 + 미래 2칸. 대시보드 위젯의 `전주·금주·차주` 가 전부 실데이터로 찬다.

**offset 이 전부 7의 배수라 요일이 보존된다.** 8/5(수) → 7/29(수) → 7/22(수), 8/4(화) → 7/14(화). 회의가 화·수에 몰린 모양이 자연스럽게 유지된다.

> **⚠️ 8/10 이후에 실행한다면 offset 을 7의 배수로 더 밀어야 한다.** 위 표는 "이번 주 = 8/3~8/9" 를 전제한다. 8/10 이후라면 마지막 구간 offset 을 `0` 이 아니라 `+7일` 로 두거나(미래로 밀기) 전체를 7일씩 줄여야 금주 칸이 산다.

### 3.2 왜 구간 offset 인가

**회의 단위로 통째로 민다.** 회의 → 회의록 → 갱신 순서가 함께 이동하므로 내부 순서가 100% 보존된다. 행마다 시각을 개별 지정하면 순서가 깨질 위험이 있다.

**경계값 근거** — 두 경계 모두 아무 행도 없는 빈 구간에 놓는다.

| 경계 | 앞 행 | 뒤 행 | 여유 |
|---|---|---|---|
| `8/5 02:20` | 갱신 02:16:26 (회의 11) | 회의 13 시작 02:25:00 | 8분 30초 |
| `8/5 06:40` | 갱신 03:36:50 (회의 13) | 회의 15 시작 06:45:00 | 3시간 8분 |

### 3.3 실행 전에

**반드시 백업한다. 이 스크립트는 멱등하지 않다 — 두 번 돌리면 두 번 밀린다.**

```bash
docker exec secome-postgres pg_dump -U secome -d secome \
  > ~/secome-backup-before-timeshift-20260806.sql
```

**경계에 걸친 행이 없는지 사전 확인** (둘 다 0 이어야 함):

```sql
SELECT count(*) AS on_boundary FROM (
  SELECT start_at AT TIME ZONE 'UTC' AS ts FROM meeting WHERE project_id = 9
  UNION ALL SELECT created_at FROM meeting_minutes
             WHERE meeting_id IN (SELECT id FROM meeting WHERE project_id = 9)
  UNION ALL SELECT created_at FROM document_revision_suggestions WHERE project_id = 9
  UNION ALL SELECT created_at FROM documents WHERE project_id = 9
) x
WHERE ts BETWEEN timestamp '2026-08-05 02:18' AND timestamp '2026-08-05 02:22'
   OR ts BETWEEN timestamp '2026-08-05 06:38' AND timestamp '2026-08-05 06:42';
```

### 3.4 실행 SQL

`meeting`·`project` 는 `timestamptz`, 나머지는 `timestamp` 다. 그래서 헬퍼가 둘이다.

```sql
BEGIN;

CREATE FUNCTION shift_ts(ts timestamp) RETURNS timestamp AS $$
  SELECT ts - CASE
    WHEN ts <  timestamp '2026-08-05 00:00' THEN interval '21 days'
    WHEN ts <  timestamp '2026-08-05 02:20' THEN interval '14 days'
    WHEN ts <  timestamp '2026-08-05 06:40' THEN interval '7 days'
    ELSE interval '0 days'
  END;
$$ LANGUAGE sql STABLE;

CREATE FUNCTION shift_tz(ts timestamptz) RETURNS timestamptz AS $$
  SELECT ts - CASE
    WHEN ts <  timestamptz '2026-08-05 00:00+00' THEN interval '21 days'
    WHEN ts <  timestamptz '2026-08-05 02:20+00' THEN interval '14 days'
    WHEN ts <  timestamptz '2026-08-05 06:40+00' THEN interval '7 days'
    ELSE interval '0 days'
  END;
$$ LANGUAGE sql STABLE;

-- 프로젝트
UPDATE project SET created_at = shift_tz(created_at) WHERE id = 9;

-- 회의 (canceled_at 만 timestamp)
UPDATE meeting SET
    created_at     = shift_tz(created_at),
    start_at       = shift_tz(start_at),
    ended_at       = shift_tz(ended_at),
    end_started_at = shift_tz(end_started_at),
    canceled_at    = shift_ts(canceled_at)
  WHERE project_id = 9;

-- 회의록
UPDATE meeting_minutes SET
    created_at = shift_ts(created_at),
    updated_at = shift_ts(updated_at),
    deleted_at = shift_ts(deleted_at)
  WHERE meeting_id IN (SELECT id FROM meeting WHERE project_id = 9);

-- 문서 · 폴더
UPDATE documents SET
    created_at = shift_ts(created_at),
    updated_at = shift_ts(updated_at),
    deleted_at = shift_ts(deleted_at)
  WHERE project_id = 9;

UPDATE folders SET
    created_at = shift_ts(created_at),
    deleted_at = shift_ts(deleted_at)
  WHERE project_id = 9;

-- 갱신 제안 (연혁의 문서 변화 축)
UPDATE document_revision_suggestions SET
    created_at = shift_ts(created_at),
    updated_at = shift_ts(updated_at)
  WHERE project_id = 9;

-- 세션 체인: meeting → meeting_session → session_recording → session_transcription → session_utterance
UPDATE meeting_session SET
    started_at = shift_ts(started_at),
    ended_at   = shift_ts(ended_at)
  WHERE meeting_id IN (SELECT id FROM meeting WHERE project_id = 9);

UPDATE session_recording SET
    started_at = shift_ts(started_at),
    ended_at   = shift_ts(ended_at),
    created_at = shift_ts(created_at)
  WHERE session_id IN (
    SELECT s.id FROM meeting_session s
      JOIN meeting m ON m.id = s.meeting_id
     WHERE m.project_id = 9);

UPDATE session_transcription SET
    created_at = shift_ts(created_at),
    updated_at = shift_ts(updated_at)
  WHERE recording_id IN (
    SELECT r.id FROM session_recording r
      JOIN meeting_session s ON s.id = r.session_id
      JOIN meeting m ON m.id = s.meeting_id
     WHERE m.project_id = 9);

UPDATE session_utterance SET
    spoken_at = shift_ts(spoken_at),
    ended_at  = shift_ts(ended_at)
  WHERE transcription_id IN (
    SELECT t.id FROM session_transcription t
      JOIN session_recording r ON r.id = t.recording_id
      JOIN meeting_session s ON s.id = r.session_id
      JOIN meeting m ON m.id = s.meeting_id
     WHERE m.project_id = 9);

-- 알림 로그
UPDATE meeting_notification_log SET
    sent_at = shift_tz(sent_at)
  WHERE meeting_id IN (SELECT id FROM meeting WHERE project_id = 9);

DROP FUNCTION shift_ts(timestamp);
DROP FUNCTION shift_tz(timestamptz);

-- 3.5 의 검증 쿼리를 여기서 돌려보고 이상 없으면 COMMIT
-- COMMIT;
```

> `chat_message` 는 제외했다. 연혁과 무관하고, 데모에서 채팅을 열 계획이면 그때 같은 방식으로 추가한다.

### 3.5 검증 쿼리 (COMMIT 전에 같은 트랜잭션에서)

**전부 0 이어야 한다.**

```sql
-- ① 회의보다 먼저 만들어진 회의록
SELECT count(*) AS minutes_before_meeting
  FROM meeting_minutes mm JOIN meeting m ON m.id = mm.meeting_id
 WHERE m.project_id = 9 AND mm.created_at < m.start_at AT TIME ZONE 'UTC';

-- ② 회의록보다 먼저 만들어진 갱신 제안
SELECT count(*) AS revision_before_minutes
  FROM document_revision_suggestions r
  JOIN meeting_minutes mm ON mm.meeting_id = r.meeting_id
 WHERE r.project_id = 9 AND r.created_at < mm.created_at;

-- ③ 자기 첫 갱신보다 늦게 만들어진 문서
SELECT count(*) AS doc_after_own_revision FROM (
  SELECT d.id FROM documents d
    JOIN document_revision_suggestions r ON r.document_id = d.id
   WHERE d.project_id = 9
   GROUP BY d.id, d.created_at
  HAVING min(r.created_at) < d.created_at) x;

-- ④ 프로젝트 생성보다 먼저인 문서
SELECT count(*) AS doc_before_project
  FROM documents
 WHERE project_id = 9
   AND created_at < (SELECT created_at AT TIME ZONE 'UTC' FROM project WHERE id = 9);
```

**주차 분포 확인** — 4주 연속(7/13·7/20·7/27·8/3)으로 나와야 한다.

```sql
SELECT date_trunc('week', start_at)::date AS week, count(*) AS meetings
  FROM meeting WHERE project_id = 9 GROUP BY 1 ORDER BY 1;

SELECT date_trunc('week', created_at)::date AS week, count(*) AS revisions,
       count(*) FILTER (WHERE status = 'APPLIED') AS applied
  FROM document_revision_suggestions WHERE project_id = 9 GROUP BY 1 ORDER BY 1;

SELECT date_trunc('week', mm.created_at)::date AS week, count(*) AS minutes
  FROM meeting_minutes mm JOIN meeting m ON m.id = mm.meeting_id
 WHERE m.project_id = 9 GROUP BY 1 ORDER BY 1;
```

기대값:

| week | meetings | minutes | revisions (applied) |
|---|---|---|---|
| 7/13 | 4 | 0 | 0 |
| 7/20 | 1 | 1 | 6 (0) |
| 7/27 | 2 | 1 | 8 (4) |
| 8/3 | 2 | 1 | 4 (4) |

### 3.6 재배치 후 주의사항

1. **`documents.updated_at` 은 `@LastModifiedDate` 다** (`Document.java:69-71`). SQL 로 과거로 밀어도 앱에서 그 문서를 한 번 저장하면 JPA 가 오늘로 덮어쓴다.
   - → **데모 전까지 문서를 편집하지 않는다.**
   - → **연혁의 "문서 변화" 근거는 `document_revision_suggestions.created_at` 을 1순위로 쓴다.** `documents.updated_at` 은 보조 지표로만.
2. **AI 서버 재임베딩.** `documents.updated_at` 이 바뀌면 lazy sync 가 변경으로 보고 다시 임베딩한다(163 chunks, 비용 미미). 첫 챗봇 호출이 느려지므로 **데모 전에 챗봇을 한 번 호출해 미리 채워둔다** (`ai/docs/API.md` 1.3 의 권고).
3. **스크립트를 두 번 돌리지 않는다.** 멱등하지 않다.

---

## 4. 남은 리스크

| 항목 | 내용 | 대응 |
|---|---|---|
| 회의록 없는 회의 6건 | 회의 5·6·7·8·9·12 는 회의록이 없다(테스트/중복). 그대로 세면 "회의 N건" 이 부풀고 칸을 열면 비어 있다 | **회의록 있는 회의만 집계**하거나 별도 표기 |
| 미종료 회의 3건 | 회의 5·8·12 는 `ended_at IS NULL`. "진행 중" 으로 보일 수 있다 | 연혁 집계에서 제외하거나 종료 처리 |
| 중복 갱신 계상 | `쇼핑몰 요구사항 명세서` 가 회의 13 에서 2분 간격으로 두 번 APPLIED (03:34, 03:36) | 문서 단위 dedup |
| 0주차가 빈다 | `project_interview_answer` 가 프로젝트 9 에 0건. "프로젝트가 이렇게 시작됐다" 를 채울 원료가 없다 | 1주차 headline 을 "프로젝트 시작 · 기획 문서 3건" 으로 |
| 회의록 섹션 흔들림 | 2.3 참고 | LLM 추출로 흡수. 프롬프트 고정은 별건 |

---

## 5. 다음 단계

1. **3장 실행** — 백업 → 사전 확인 → SQL → 검증 → COMMIT
2. 연혁 항목 생성 API (`project_timeline_entries` + AI 서버 엔드포인트 1개)
3. 스케줄러 + Web Push
4. 연혁 화면 + 대시보드 위젯
