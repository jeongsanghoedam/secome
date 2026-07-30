# 세션 STT 변환 트리거 결정 (요약)

- 날짜: 2026-07-29
- 대화 전문: [2026-07-29-stt-trigger-discussion-log.md](2026-07-29-stt-trigger-discussion-log.md)
- 관련: [spec/session-transcription.md](spec/session-transcription.md) · 계획 문서 `2026-07-29-session-stt.md` 의 ②

계획 문서에서 **미결정으로 남아 ③④⑤를 막고 있던 "변환 트리거"** 를 정한 기록이다.

## 결정

**세션 STT 변환은 스케줄러 폴링으로 기동한다(B).**

웹훅은 녹음 완료 상태만 확정하고 200 을 반환한다. 별도 스케줄러가 "변환 대기" 상태의 세션을
주기적으로 주워 변환한다.

## 검토한 대안

| | 방식 | 결과 |
| --- | --- | --- |
| **A** | 웹훅이 커밋 후 배경 작업을 즉시 기동 | 버림 |
| **B** | 스케줄러가 대기 중인 세션을 폴링해서 주움 | **채택** |
| **C** | 사용자가 변환 API 를 호출 | 버림 (원래 요구사항이었음) |

먼저 짚어둘 제약: **웹훅 핸들러 안에서 STT 를 부르는 선택지는 없다.** LiveKit 은 2xx 가 아니면
무한 재전송하고 STT 는 수 분 걸린다. 그래서 "자동" 은 언제나 "웹훅은 상태만 찍고 → 별도 작업이
변환" 형태가 된다. 웹훅은 신호이지 실행자가 아니다.

## A 를 버린 이유

핵심은 **동기 요청/응답이 결과의 유일한 사본을 응답 본문에 담는다**는 점이다. `ai` 서버는 무상태
변환기라 결과를 저장하지 않으므로, 응답이 사라지면 결과도 사라진다.

백엔드가 STT 응답을 받기 전에 죽으면:

- 프로세스만 죽으면 OS 가 FIN 을 보내고, AI 서버의 응답 쓰기에 RST 가 돌아와 버려진다
- 머신째 죽으면 재전송을 15분쯤 하다 `ETIMEDOUT` 으로 포기하고 버려진다

어느 쪽이든 **변환은 끝까지 수행됐고(비용 지불 완료) 결과만 소멸한다.** 되찾으려면 재변환뿐이다.

그런데 더 나쁜 건 그 다음이다. **재개할 주체가 없다.**

- 호출 전 `PROCESSING` 을 찍어뒀다면 그 행은 영원히 `PROCESSING` 이다. `COMPLETED` 도 `FAILED` 도
  아니라 아무도 다시 집지 않는다
- 아무것도 안 찍었다면 흔적조차 없다

즉 A 의 결함은 "응답을 못 받는 것" 이 아니라 **"못 받았다는 사실을 아무도 모른다"** 이다.
에러도 알림도 없이 그 세션만 대화로그가 비어 있게 된다.

> B 라고 응답을 건져내지는 못한다. 크래시 시 변환 작업이 날아가는 건 같다.
> 차이는 **할 일이 살아남느냐**다 — B 는 굳은 행을 다음 주기가 회수한다.

## B 를 고른 이유

1. **비용이 A 보다 적다.** `@EnableAsync`·executor 설정·커밋 후 기동 배선이 필요 없다
2. **재시도와 유실 복구가 기본 동작**이다. A 는 안전망을 따로 만들어야 하는데 그 안전망이 곧 B 다
3. **UX 손해가 사실상 없다** (아래)
4. 나중에 즉시성이 더 필요하면 B 위에 웹훅 기동을 얹으면 된다 — 그때 A 는 최적화지 정합성
   책임자가 아니라서 실패해도 조용히 잃지 않는다

### 지연은 문제가 아니다

논의 중 뒤집힌 판단이다. 처음엔 60초 주기를 기준으로 얘기해서 UX 손해가 있어 보였지만,
**주기는 설계 상수**다.

전체 파이프라인은 웹훅 도착(수 초) + STT(분 단위) + 저장이다. 10분 세션이면 STT 만 보통 1~3분.

- 60초 주기 → 평균 +30초
- **5초 주기 → 평균 +2.5초**

1~3분 위의 2.5초는 감지되지 않는다. UX 논점은 "낮은 지연" 을 요구하는 것이지 A 를 요구하는 게
아니었다.

### 폴링 부하도 문제가 아니다

5초 주기는 하루 17,280회, **0.2 QPS** 다. 빈도는 논의 대상이 아니다.

문제는 쿼리 한 방의 비용인데, 여기 함정이 있다. `status='COMPLETED'` 는 시간이 지나면 거의 모든
행에 해당해서 **인덱스를 걸어도 안 듣는다.** 선택도가 높은 건 "변환 대기" 쪽이다.

```sql
CREATE INDEX idx_session_recording_pending
    ON session_recording (id)
    WHERE transcription_status = 'PENDING';
```

부분 인덱스는 대기 중인 행만 담는다. 테이블이 아무리 커져도 인덱스는 거의 비어 있고, 쿼리 비용이
전체 크기와 무관해진다. 변환이 끝나면 행이 인덱스에서 빠져 쓰기 부담도 없다.

## 결정에서 파생된 제약

**1. 변환 상태를 DB 에 내구적으로 남긴다.** `PENDING/PROCESSING/DONE/FAILED`.
B 에서는 선점 표시가 없으면 변환이 도는 중에 다음 주기가 같은 세션을 또 집는다.

**2. 트랜잭션을 3단으로 쪼갠다.** 이건 A 를 골랐어도 필요했다.

```
짧은 tx  : 행을 찾아 PROCESSING 으로 선점하고 커밋
tx 밖    : STT 호출 (분 단위)
짧은 tx  : 발화 저장 + DONE
```

분 단위 외부 호출을 트랜잭션 안에 두면 커넥션 풀이 마르고, Postgres 에서는 오래 열린 트랜잭션이
vacuum 기준선을 붙잡아 DB 전체의 죽은 튜플이 회수되지 않는다.

> 스프링 함정: 같은 빈 안에서 자기 호출하면 프록시를 안 타서 `@Transactional` 이 걸리지 않는다.
> 빈을 나누거나 호출 구조를 갈라야 위 그림이 실제로 성립한다.

**3. 비동기는 쓰지 않는다.** 트랜잭션 분리와 비동기는 **독립된 관심사**다.

| | 트랜잭션 밖으로 빼기 | 비동기 |
| --- | --- | --- |
| 해결하는 문제 | 커넥션 점유 · vacuum 지연 | 호출자를 안 붙잡기 · 병렬 변환 |
| A | 필요 | **필요** (웹훅 200 반환) |
| B | 필요 | 선택 (병렬화할 때만) |

`fixedDelay` 는 실행이 겹치지 않으므로 스케줄러 스레드가 몇 분 블로킹돼도 상관없다. 변환이 직렬로
돌 뿐이다. 병렬이 필요해지면 그때 도입한다.

**4. 웹훅은 A·B 무관하게 필요하다.** 트리거라서가 아니라, 다른 데서 얻을 수 없는 두 가지를 주기
때문이다 — `objectKey`, 그리고 **LiveKit 기준 실제 녹음 시작 시각**(`timeAt()` 의 기준점).
게다가 B 가 줍는 `COMPLETED` 를 찍는 게 웹훅이라, **웹훅 없는 B 는 폴링할 대상이 없다.**

## 할 일 (stacked PR)

```
feat/speech-to-text  (머지됨, PR #88)
└── PR1  웹훅 수신
    └── PR2  외부 연결 (presigned URL + AI 서버 호출)
        └── PR3  발화 도메인 + 변환 서비스 본체
            └── PR4  스케줄러 = 트리거
                └── PR5  대화로그 조회
```

PR3 까지는 "부르면 한 세션을 변환하는 함수" 를 완성하는 것이고, PR4 에서 처음으로 자동으로 돈다.

### PR1 — 웹훅 수신

| 파일 | 역할 |
| --- | --- |
| `meeting/presentation/LiveKitWebhookController` | `POST /webhooks/livekit` |
| `meeting/infrastructure/LiveKitWebhookVerifier` | 서명 검증 + LiveKit 어휘 → 우리 어휘 번역 |
| `meeting/application/RecordingFinished` | 정적 팩토리 `completed()` / `failed()` |
| `meeting/application/FinishSessionRecordingService` | 결과 확정 |
| `meeting/application/InvalidWebhookSignatureException` | `MEETING_013` |

곁들일 것:

- `SessionRecording.isFinished()` — 지금 `requireNotFinished()` 가 private 이라 중복 웹훅 필터용으로
  하나 열어야 한다
- `ErrorCode.MEETING_013(UNAUTHORIZED, "녹음 웹훅의 서명이 유효하지 않습니다.")` — 현재 `MEETING_012` 까지
- `SecurityConfig` 에 `/webhooks/livekit` permitAll
- `WebhookReceiver` 빈은 **이미 있다** (`global/LiveKitConfig.java:33`)

함정 5개는 계획 문서에 정리된 그대로 — 본문 `byte[]` 수신, `consumes` 미제한, 서명만 맞으면 무조건
200, 나노초 시각·둘 다 0이면 실패 확정, `EGRESS_COMPLETE` 만 성공.

### PR2 — 외부 연결

- **S3 SDK 의존성 추가** — `build.gradle` 에 지금 없다
- `meeting/application/RecordingFileLocator` 포트 + `meeting/infrastructure/` 어댑터
  ([ADR 0013](adr/0013-outbound-port-for-external-systems.md))
- `AiServerClient.sessionTranscribe()` — 계약은 확정됨:
  요청 `{audioUrl, language}`, 응답 `{utterances:[{startSeconds, endSeconds, text}]}`
- **타임아웃을 넉넉히** — 기본값이면 분 단위 변환에서 끊긴다

### PR3 — 발화 도메인 + 변환 서비스

- `meeting/domain/Utterance` — `(sessionId, startAt: Instant, endAt: Instant, text)`.
  **절대 시각으로 저장**하고, 환산은 `SessionRecording.timeAt()` 이 이미 한다
- `UtteranceRepository`
- 변환 상태 필드 `PENDING/PROCESSING/DONE/FAILED`
- 마이그레이션 `V<UTC yyyyMMddHHmmss>__*.sql`
- `TranscribeSessionService` — 선점 → STT → 저장 3단 (위 제약 2 참고)

### PR4 — 스케줄러 (트리거)

- `@Scheduled(fixedDelayString = "5000")`
- **부분 인덱스** 마이그레이션
- **선점 회수** — `PROCESSING` 이 일정 시간을 넘으면 버려진 걸로 보고 재시도
- **세션 단위 예외 격리** — `MeetingNotificationScheduler:44` 의 TODO 가 경고하는 함정. 한 건 실패가
  루프를 끝내면 뒤가 전부 누락되고, 기록이 안 남아 다음 주기에 또 터져 배치가 영구 정지한다
- 로그는 **일감을 찾았을 때만** (매 틱 로깅하면 하루 1.7만 줄)

### PR5 — 대화로그 조회

- `ORDER BY start_at` 정렬 조회. 별도 엔티티로 저장하지 않는다
- 권한 검사 — `MEETING_003` 이 이미 그 자리
- **녹음이 없는 세션과 실패한 세션을 구분**해서 알려준다. 둘 다 오류가 아니다

## 아직 정하지 않은 것

| 언제 | 정할 것 |
| --- | --- |
| PR2 | presigned URL 만료 시간 |
| PR2 | LiveKit 이 보는 엔드포인트와 `ai` 서버가 보는 엔드포인트를 갈라야 하는지 (지금 `recording.storage.*` 는 하나뿐) |
| PR3 | 변환 상태를 `SessionRecording` 에 둘지 별도 테이블로 뺄지 |
| PR3 | `language` 를 `"ko"` 로 고정할지 |
| PR4 | 선점 회수 타임아웃 값 |
| PR5 | 조회 권한 범위 — 회의 참여자만 / 프로젝트 멤버 전체 |

## 이 스택 밖의 별건

- **`SessionRecorder` 가 아직 아무 데서도 호출되지 않는다.** `feat/session-end-282` 가 develop 에 들어온
  뒤 `start`/`stop` 두 줄을 붙여야 녹음이 시작된다. **이게 없으면 위 스택 전체가 돌 데이터가 없다**
- **`AiServerClient.finalize()` 가 존재하지 않는 엔드포인트를 부른다.** `/ai/meetings/finalize` 를
  호출하는데 AI 서버 라우트는 `session-transcribe`·`session-summary`·`final-summary` 뿐이다.
  develop 쪽 이슈
- `SessionService.replace()` 가 진행 중 세션까지 지운다. `session_recording` FK 때문에 녹음 기록이
  함께 날아간다
- 계획 문서 `2026-07-29-session-stt.md` 가 untracked 이고 `backend/` 루트에 있다. 링크가 `../spec/`,
  `../adr/` 라 `backend/docs/` 로 옮겨야 맞고, ADR 링크 두 개가 `0011` → `0013` 으로 바뀌어 깨져 있다

## ADR 로 남길 것 (제안)

AGENTS.md 의 ADR 트리거("여러 대안 중 하나를 고른 결정")에 해당한다. 아직 쓰지 않았다.

> **결정**: 세션 STT 변환은 스케줄러 폴링으로 기동한다.
>
> **근거**: 웹훅 즉시 기동(A)은 크래시 시 변환 결과가 조용히 영구 손실되고 재개할 주체가 없다.
> 폴링은 재시도·유실 복구가 기본 동작이며, 지연은 주기(5초)로 조절 가능해 UX 손해가 사실상 없다.
> 부분 인덱스로 폴링 부하도 제거된다.
>
> **결과**: 변환 상태 필드와 선점 회수 로직이 필요해진다. 즉시성이 더 필요해지면 웹훅 기동을
> 안전망 위에 얹는 방향으로 확장한다.
