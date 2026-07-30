# 세션 대화기록(STT) 연동 작업 계획

작성일: 2026-07-30
기준 커밋: `acc78f1` (develop)
브랜치: `feat/session-transcription`
논의 전문: [2026-07-30-session-transcription-discussion-log.md](2026-07-30-session-transcription-discussion-log.md)

녹음 완료 웹훅까지는 develop 에 들어와 있다. 이 문서는 **거기서부터 발화가 DB 에 쌓이기까지**를
어떻게 만들지 정리한다. 결정된 것과 아직 안 정한 것을 구분해 적었고, 다른 환경에서 이어서
작업할 수 있도록 배경까지 함께 남긴다.

규칙 문서는 [spec/session-recording.md](spec/session-recording.md) 와
[spec/session-transcription.md](spec/session-transcription.md) 다. 이 문서는 그 규칙을
**어떻게 구현할지**를 다루므로, 규칙 자체가 바뀌면 spec 을 고치고 이 문서는 버린다.

---

## 1. 지금 어디까지 되어 있나

```
세션 시작 → SessionRecorder.start()
             └─ LiveKitEgressClient.startAudioRecording("10", "meetings/10/sessions/100")
                └─ LiveKit Cloud 에게 "이 방 녹음해서 S3 에 올려라" (자격증명까지 넘긴다)
                   → egressId 를 받아 session_recording 에 RECORDING 으로 저장

                    ★ 파일 업로드는 우리 서버를 거치지 않는다. LiveKit Cloud → 저장소 직행.

세션 종료 → SessionRecorder.stop() → stopEgress
             (참가자가 모두 나가면 요청 없이도 LiveKit 이 끝낸다)

수 초~수 분 뒤 → POST /webhooks/livekit (egress_ended)
                 └─ LiveKitWebhookVerifier   서명 검증 + objectKey/startedAt/endedAt 추출
                    └─ FinishSessionRecordingService   status = COMPLETED

           ┌──────────── 여기까지 완료. 아래가 이번 작업 ────────────┐

              presigned URL 발급 → ai 서버 POST /ai/meetings/session-transcribe
              → utterances[] → 절대 시각 환산 → DB 저장
```

`ai` 서버 엔드포인트는 이미 구현돼 있다 (`ai/meetings/transcribe.py`).
설계 근거는 [../../ai/docs/specs/2026-07-29-session-transcribe-design.md](../../ai/docs/specs/2026-07-29-session-transcribe-design.md).

---

## 2. presigned URL 이 무엇인가

S3(호환) 객체는 기본적으로 비공개다. 읽으려면 자격증명이 있어야 한다. 그런데 `ai` 서버에는
저장소 자격증명을 주지 않기로 했다(spec 의 책임 분담). 그래서 **백엔드가 자격증명으로
"이 파일을, 이 시각까지, GET 만" 이라는 허가증을 서명해 URL 쿼리스트링에 실어 준다.**

```
https://<저장소>/secome-recordings/meetings/10/sessions/100.ogg
  ?X-Amz-Algorithm=AWS4-HMAC-SHA256
  &X-Amz-Credential=...
  &X-Amz-Date=20260730T060000Z
  &X-Amz-Expires=900          ← 15분 뒤 만료
  &X-Amz-SignedHeaders=host   ← ★ host 가 서명 대상에 들어간다
  &X-Amz-Signature=...
```

작업하며 반드시 기억할 성질 셋:

1. **만료가 있다.** URL 을 DB 에 저장하면 안 된다. 쓰기 직전에 발급한다.
2. **`host` 가 서명에 포함된다.** `minio:9000` 으로 서명한 URL 을 공개 도메인으로 바꿔 쓰면
   서명 불일치로 403 이다. 발급 후 주소를 갈아끼울 수 없다.
3. **발급에 네트워크 통신이 없다.** 순수 HMAC 계산이라 저장소가 죽어 있어도 URL 은 나온다.
   "URL 이 나왔다"가 "파일이 있다"를 뜻하지 않는다 — 실패는 다운로드 시점에야 드러난다.

---

## 3. 확정된 결정

| # | 항목 | 결정 |
| --- | --- | --- |
| 1 | 저장소 존재 여부 | **없다.** compose 어디에도 `minio` 서비스가 없고 `.env.example` 에 `RECORDING_S3_*` 가 없다. 이번 작업에서 새로 구축한다 |
| 2 | 저장소 종류 | EC2 에 **MinIO**, Caddy 로 **공개 HTTPS 노출** |
| 3 | presign 주소 | **업로드·presign 모두 같은 공개 HTTPS 주소**를 쓴다 |
| 4 | 작업 범위 | 저장소 구축 + presign + `ai` 호출 + 결과 저장을 **한 PR** 로 |
| 5 | 결과 저장 | 포함한다 (단 `StubSessionTranscriptReader` 교체는 제외) |
| 6 | 변환 실행 | **스케줄러 단독.** 웹훅은 상태만 남기고 즉시 200 |
| 7 | 재시도 포기 | **4xx 즉시 실패 확정 / 5xx·타임아웃은 N회 후 확정** |
| 8 | 25MB 상한 | 녹음 **오디오 비트레이트를 32kbps 로** 낮춘다 |
| 9 | 타임아웃 | **STT 전용 `RestClient` 를 분리**한다 (요약은 200초 유지) |
| 10 | 검증 방법 | MinIO 에 샘플 업로드 + `session_recording` 에 `COMPLETED` 행 직접 주입 |
| 11 | 변환 상태 | **`session_transcription` 별도 테이블** |
| 12 | 발화 | **`session_utterance` 별도 테이블** (절대 시각 저장) |
| 13 | 일감 생성 | **스케줄러가 파생시킨다.** 웹훅은 `session_recording` 만 건드린다 |

### 왜 그렇게 정했나 (되짚을 때 필요한 것만)

**② 공개 노출이 선택이 아닌 이유.** LiveKit Cloud 를 쓰고(`livekit-manual-test.md`),
파일 업로드 주체가 LiveKit Cloud 다. 즉 **LiveKit 이 인터넷으로 우리 저장소에 닿아야 한다.**
LiveKit Cloud 는 자체 파일 보관을 제공하지 않으므로 외부 저장소가 반드시 필요하고,
사설 IP·self-signed 인증서로는 업로드하지 못한다.

**③ 하나로 통일한 결과.** 서명에 `host` 가 들어가므로(2절) 업로드용과 presign 용 주소가
다르면 프로퍼티를 둘로 나눠야 한다. 공개 HTTPS 하나로 통일하면 `RecordingStorageProperties`
를 **그대로 두고 `endpoint` 에 공개 주소만 넣으면 된다.** 대가는 서명된 URL 이 공개망을
타는 것인데(HTTPS 로 암호화되고 만료가 짧다), 그 대신 발급된 URL 을 사람이 `curl` 로 바로
열어볼 수 있어 문제 생겼을 때 원인 추적이 된다.

**⑥ 스케줄러 단독인 이유.** spec 이 *"서버가 내려갔다 올라와도 다시 시도된다"* 를 요구하므로
인메모리 `@Async` 로는 충족할 수 없다. 상태를 DB 에 두고 스케줄러가 줍는 구조가 필요한데,
그렇다면 `@Async` 를 겹쳐 두는 것은 **같은 녹음을 두 경로가 동시에 잡는 경쟁**만 만든다.
스케줄러 하나면 실행 경로가 하나라 선점 로직이 단순해진다. 변환 자체가 수 분 걸리므로
스케줄러 주기만큼의 지연은 체감되지 않는다.

웹훅 스레드에서 동기로 부르는 선택지는 애초에 없다 — 2xx 가 늦으면 LiveKit 이 같은 웹훅을
재전송한다(`LiveKitWebhookController` 의 전제).

**⑦ 4xx 와 5xx 를 나누는 이유.** `ai` 서버의 4xx 는 파일이 25MB 를 넘거나 형식을 알 수 없는
경우다 — **다시 호출해도 결과가 같다.** 5xx 는 GMS 장애·서명 만료·네트워크라 재시도할 값이
있다. 구분하지 않으면 25MB 초과 파일을 N 번 더 내려받아 올리며 GMS 호출비와 시간을 버린다.

**⑧ 비트레이트를 낮추는 이유.** `ai/meetings/transcribe.py:32` 의 상한이 25MB 다.
LiveKit 기본 오디오 비트레이트는 128kbps 라 **약 27분이면 상한에 닿는다.**

| 비트레이트 | 25MB 로 커버되는 길이 |
| --- | --- |
| 128kbps (현재) | 약 27분 |
| 32kbps | 약 110분 |
| 24kbps | 약 145분 |

Opus 32kbps 는 회의 음성에 충분하다(음악이 아니고, whisper 는 내부적으로 16kHz 로
다운샘플링한다). 오디오 분할은 `ai` 설계문서 9장에서 범위 제외로 빠져 있어 지금 만들지 않는다.

**⑨ 타임아웃을 분리하는 이유.** `AiRestClientConfig` 는 `RestClientCustomizer` 라
**주입되는 모든 `RestClient.Builder` 에 200초가 적용된다**(그 클래스 주석에 그렇게 적혀 있다).
`ai` 서버 STT 는 최악 420초다 — 다운로드 120초(`transcribe.py:25`) + 변환 300초
(`ai/llm/client.py:45`). 그대로 두면 백엔드가 먼저 끊는다.

전역으로 올리지 않는 이유: STT 는 **스케줄러 스레드**에서 돌아 오래 매달려도 사용자에게 직접
영향이 없지만, 요약(`finalize`/`finalSummary`)은 **회의 종료 시 사용자 요청 경로**다. 여기까지
450초로 늘리면 GMS 가 먹통일 때 요청 스레드를 7분 넘게 점유한다. 두 경로의 인내심이 달라야
한다.

**⑩ 웹훅 없이 검증되는 이유.** LiveKit Cloud 는 로컬 백엔드로 웹훅을 보낼 수 없다.
그런데 ⑥ 에서 트리거를 스케줄러로 정했으므로, **MinIO 에 오디오를 올려두고
`session_recording` 에 `COMPLETED` 행을 직접 넣으면 스케줄러가 주워 간다.** 웹훅과 LiveKit
없이 presign → `ai` 호출 → 저장 → 절대 시각 환산까지 로컬에서 전부 확인된다.

**⑪ 상태를 나누는 이유.** `session_recording.status = COMPLETED` 는 "파일이 준비됐다"까지만
말한다. "변환했는가 / 몇 번 실패했는가"는 다른 관심사이고, spec 도 `session-recording.md` 와
`session-transcription.md` 로 나뉘어 있다. `SessionRecording` 이 두 개의 상태머신을 갖지 않게
한다.

**⑫ 발화 단위로 저장하는 이유.** 회의록 생성에는 발화 단위가 필요 없다 —
`ai/application/MeetingSummaryService.java:18` 에 *"세션별 STT 는 세션 하나당 텍스트 한 덩어리"*
라고 적혀 있다. 그런데 spec 이 *"발화마다 절대 시각이 저장되므로 정렬만으로 순서가 정해진다"*
를 보장하고 책임 표에 **"대화로그 조회"** 가 백엔드 몫으로 잡혀 있다. 즉 발화 단위는 **아직
만들지 않은 조회 기능**을 위한 것이고, 나중에 JSON 을 풀어헤치는 마이그레이션을 하느니
지금 테이블로 둔다.

**⑬ 일감을 웹훅이 선언하지 않는 이유.** 웹훅이 `PENDING` 행을 만들면 일감이 **이벤트**에서
나온다. 이벤트는 한 번 지나가면 없어서, 생성이 빠진 녹음은 아무도 다시 보지 않는다 — 에러도
알림도 없이 그 세션만 대화로그가 빈다. 스케줄러가 만들면 일감이 **상태**에서 파생되므로
`COMPLETED` 가 어떤 경로로 생겼든(수동 주입, 백필, 과거 데이터) 결국 집힌다. ⑥ 에서 실행을
상태 기반으로 정한 것과 같은 원리를 생성에도 적용하는 셈이다.

대가는 둘이다. **훑기 조건이 곧 일감의 정의**라서 "변환하면 안 되는 `COMPLETED`" 가 생기면
그 쿼리에 제외 규칙이 쌓인다. 그리고 `session_transcription` 행의 의미가 "해야 할 일"에서
**"이미 집었다는 증거"** 로 바뀐다 — 훑기가 *행이 없다*를 조건으로 쓰기 때문이다.

> 그래서 스케줄러를 **등록·처리 2단계**로 나눈다. 등록이 `PENDING` 행을 미리 만들어 두면
> 대기열이 테이블로 보여서, 웹훅 선언 방식의 유일한 실질 이점(밀린 양을 조회 한 번으로 확인)을
> 그대로 얻는다. 한 단계로 합쳐 만들자마자 처리하면 `PENDING` 은 아무도 못 보는 유령이 된다.

---

## 4. 구현하며 정한 값

제안값 그대로 갔다. 되돌리기 싼 것들이라 막지 않고 진행했고, 근거만 남긴다.

| 항목 | 값 | 근거 |
| --- | --- | --- |
| presigned URL 만료 | 15분 | 발급 직후 쓰이므로 짧아도 된다. `ai` 다운로드 타임아웃 120초보다 충분히 길다 |
| 재시도 상한 N | 5회 | — |
| 스케줄러 주기 | 1분 | 변환이 수 분 걸려 이보다 촘촘할 이유가 없다 |
| 오디오 비트레이트 | 32kbps | 3절 ⑧ 표 |
| `application` 포트 이름 | `RecordingFileLocator` | ADR 0013 — 우리 언어로. 메서드는 `temporaryUrl()` 이라 **만료된다는 사실이 이름에 남는다** |
| 선점 회수 타임아웃 | 15분 | `RUNNING` 이 이보다 오래면 버려진 것으로 보고 다시 집는다. STT 최악 420초의 두 배 여유 |
| `language` | `"ko"` 고정 | 회의가 한국어다. 다국어가 필요해지면 그때 세션 속성으로 뺀다 |

---

## 5. 손대야 할 곳

### 5.1 인프라

- `docker-compose.prod.yml` / `.dev.yml` 에 `minio` 서비스 추가 (볼륨 포함)
- `.env.example` 에 `RECORDING_S3_ENDPOINT` / `_BUCKET` / `_ACCESS_KEY` / `_SECRET_KEY` 추가
- Caddy 에 MinIO 라우팅 추가 → `infra/README.md` 의 경로 매핑 표와 포트 표도 같이 갱신
- **버킷 익명 읽기 차단**을 반드시 설정한다. 공개 노출이므로 기본값에 기대면 안 된다
- 25MB 파일이 Caddy 를 통과하므로 업로드·다운로드 크기 제한이 걸리지 않는지 확인

### 5.2 백엔드

| 파일 | 할 일 |
| --- | --- |
| `build.gradle` | `software.amazon.awssdk:s3` 추가 (`S3Presigner`) |
| `meeting/application/` 새 포트 | presigned URL 발급. 이름은 우리 언어로 (ADR 0013) |
| `meeting/infrastructure/` 새 구현 | `S3Presigner` 로 포트 구현 |
| `LiveKitEgressClient.java:36-37` | `null, null` 자리가 `EncodingOptionsPreset`, `EncodingOptions` 다 (javap 로 확인함). `EncodingOptions` 에 `audioBitrate` 지정 |
| `AiRestClientConfig.java` | STT 전용 `RestClient` 분리. 기존 주석의 "모든 builder 에 자동 적용" 의도를 깨지 않게 |
| `AiServerClient.java` | `transcribe()` 추가 + 요청/응답 record |
| 새 도메인 | `SessionTranscription`, `SessionUtterance` + Repository |
| 새 application | 변환 유스케이스 + `@Scheduled` 진입점 |
| 마이그레이션 | `V<UTC yyyyMMddHHmmss>__add_session_transcription.sql` — **순번(V7,V8) 금지**(AGENTS.md) |

절대 시각 환산은 `SessionRecording.timeAt(offsetSeconds)` 가 이미 있다. 새로 만들지 않는다.

### 5.3 `ai` 서버 — 이 수정 없이는 전 구간이 실패한다

`ai/meetings/transcribe.py:35`:

```python
SUPPORTED_EXTENSIONS = {".mp3", ".mp4", ".mpeg", ".mpga", ".m4a", ".wav", ".webm"}
```

우리가 만드는 파일은 `.ogg` 다 (`LiveKitEgressClient.java:24`). 목록에 없으므로
`_extension_from_url` 이 `None` 을 돌려주고, Content-Type 폴백(`:48`)은
`"audio/ogg": ".webm"` 으로 **컨테이너를 잘못 매핑**한다. 게다가 MinIO 가 `audio/ogg` 를
돌려주지 않으면(LiveKit 이 업로드 시 Content-Type 을 안 실으면 `application/octet-stream`)
그마저 실패해 **400** 이 난다.

- `SUPPORTED_EXTENSIONS` 에 `.ogg` 추가 — whisper-1 은 실제로 ogg 를 받는다
- `CONTENT_TYPE_EXTENSIONS` 의 `"audio/ogg": ".webm"` → `".ogg"` 로 정정
- `:113` 의 안내 문구에도 `.ogg` 반영

---

## 6. 스키마

```sql
CREATE TABLE session_transcription (
    id            BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    recording_id  BIGINT      NOT NULL REFERENCES session_recording (id),
    status        VARCHAR(20) NOT NULL,   -- PENDING / RUNNING / COMPLETED / FAILED
    attempts      INT         NOT NULL DEFAULT 0,
    last_error    VARCHAR(500),
    created_at    TIMESTAMP   NOT NULL,
    updated_at    TIMESTAMP,
    CONSTRAINT uk_session_transcription_recording_id UNIQUE (recording_id)
);

CREATE TABLE session_utterance (
    id               BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    transcription_id BIGINT    NOT NULL REFERENCES session_transcription (id),
    -- 절대 시각. SessionRecording.timeAt() 으로 환산해 넣는다. 조회는 정렬만으로 끝난다.
    spoken_at        TIMESTAMP NOT NULL,
    ended_at         TIMESTAMP NOT NULL,
    text             TEXT      NOT NULL
);
CREATE INDEX idx_session_utterance_transcription ON session_utterance (transcription_id, spoken_at);
```

`PENDING` 행은 **스케줄러가 만든다**(결정 ⑬). 웹훅 코드는 건드리지 않는다.

부분 인덱스를 하나 더 둔다. `status='COMPLETED'` 는 시간이 지나면 거의 모든 행에 해당해서
인덱스를 걸어도 안 듣지만, 아직 안 끝난 쪽은 선택도가 높다.

```sql
CREATE INDEX idx_session_transcription_unfinished
    ON session_transcription (status, updated_at)
    WHERE status IN ('PENDING', 'RUNNING');
```

변환이 끝나면 행이 인덱스에서 빠지므로 테이블이 커져도 인덱스는 거의 비어 있고, 매 분 도는
훑기 비용이 전체 크기와 무관해진다.

---

## 7. 검증 절차 (로컬)

1. MinIO 를 띄우고 버킷 생성, 익명 읽기 차단 확인
2. 짧은 한국어 음성 파일을 `meetings/1/sessions/1.ogg` 로 업로드
3. `session_recording` 에 `COMPLETED` 행을 직접 넣는다 — `object_key` 는 2번 경로,
   `started_at`/`ended_at` 은 임의의 실제 구간

   ```sql
   INSERT INTO session_recording (session_id, egress_id, status, object_key, started_at, ended_at, created_at)
   VALUES (1, 'manual-test-1', 'COMPLETED', 'meetings/1/sessions/1.ogg', now() - interval '10 min', now(), now());
   ```
4. 백엔드와 `ai` 서버를 띄우고 스케줄러가 돌기를 기다린다
5. 확인할 것
   - `session_transcription.status` 가 `COMPLETED`
   - `session_utterance` 에 발화가 쌓이고 `spoken_at` 이 증가한다
   - `spoken_at` 이 `session_recording.started_at` + 오프셋과 맞는다 (환산 검증)
6. 실패 경로도 본다
   - `object_key` 를 없는 경로로 → `ai` 가 502 → **재시도**되는지
   - 25MB 초과 파일 → `ai` 가 400 → **즉시 실패 확정**되고 재시도하지 않는지

LiveKit 연동(녹음 → 업로드 → 웹훅)은 로컬에서 확인할 수 없다. 배포 후 8절을 따른다.

---

## 8. 배포 후 반드시 확인할 것 — `objectKey` 실측

**이것이 이번 작업에서 로컬 검증으로 못 걸러지는 유일한 지점이다.**

`LiveKitWebhookVerifier.java:87` 이 `FileInfo.getFilename()` 을 그대로 `objectKey` 로 쓴다.
이 값이 무엇인지 아직 아무도 실물로 확인하지 않았다.

- `meetings/10/sessions/100.ogg` — 버킷 상대 키. presign 에 그대로 쓰면 된다
- `secome-recordings/meetings/...` — 버킷명 포함. 앞을 떼야 한다
- `/out/meetings/...` — 컨테이너 로컬 절대경로. 변환이 필요하다

LiveKit 버전마다 다르다. 틀리면 **presigned URL 은 정상으로 발급되고**(서명은 계산만 하므로)
다운로드에서 조용히 404 가 난다.

배포 후 첫 녹음의 웹훅 페이로드를 로그로 찍어 실제 값을 확인하고, 필요하면 그때 보정한다.
확인한 값은 이 문서에 적어 둔다.

---

## 9. 범위 밖

| 안 하는 것 | 이유 |
| --- | --- |
| 대화로그 **조회 API** | 저장까지가 이번 범위 |
| `StubSessionTranscriptReader` 교체 | 회의록 생성과 얽혀 있어 별도 작업 |
| 오디오 분할 (25MB 초과) | 비트레이트를 낮춰 상한을 110분으로 밀었다. `ai` 설계문서 9장에서도 제외 |
| `ai` 서버 SSRF 방어 | `ai` 설계문서 7장에 별도 작업으로 기록돼 있다 |
| 화자 분리 | whisper-1 이 제공하지 않는다 |

---

## 10. ADR 감

합의된 뒤에만 초안을 쓴다 (AGENTS.md — "AI 는 먼저 알린다"). 지금 후보는 하나로 묶을 수 있다.

> **세션 대화기록 변환의 실행·재시도 방식** — 도메인 이벤트나 `@Async` 가 아니라 DB 상태 +
> 스케줄러 단독으로 정한 이유(spec 의 "서버가 내려갔다 올라와도" 요구), 그리고 재시도를
> 4xx/5xx 로 가른 이유.

저장소를 공개 노출하기로 한 결정(②)도 되돌리기 비싼 축이지만, LiveKit Cloud 를 쓰는 이상
선택지가 없어 "여러 대안 중 하나를 고른 결정"에 해당하지 않는다. ADR 로 만들지 않고 이
문서에 남긴다.

---

## 11. 참고

- [spec/session-recording.md](spec/session-recording.md) — 녹음 규칙
- [spec/session-transcription.md](spec/session-transcription.md) — 대화기록 규칙과 `ai` 계약
- [adr/0013-outbound-port-for-external-systems.md](adr/0013-outbound-port-for-external-systems.md) — 포트 규칙
- [livekit-manual-test.md](livekit-manual-test.md) — LiveKit Cloud 수동 테스트. 이번 시나리오도 여기 추가한다
- [../../ai/docs/specs/2026-07-29-session-transcribe-design.md](../../ai/docs/specs/2026-07-29-session-transcribe-design.md) — `ai` 쪽 설계
