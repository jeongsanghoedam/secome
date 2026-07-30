# 세션 대화기록(STT) 연동 — 논의 전문

- 날짜: 2026-07-30
- 요약본: [2026-07-30-session-transcription-plan.md](2026-07-30-session-transcription-plan.md)
- 범위: "PR2(presigned URL + AI 서버 호출)를 구현해야 한다" 로 시작해 12개 결정을 확정하기까지

논의 당시의 표현을 그대로 남긴다. 중간에 뒤집힌 판단과, 내가 권했지만 채택되지 않은 안도
지우지 않았다. 긴 설명은 결론과 근거만 남기고 줄였다.

> **시작 시점의 상태** — `feat/livekit-webhook` 브랜치. 웹훅 수신·서명 검증·녹음 완료 확정
> (PR1)까지 develop 에 머지돼 있었고, 다음 작업이 "PR2 = presigned URL + AI 서버 호출" 로
> 잡혀 있었다.

---

## 0. 시작 요청

> PR2(presigned URL + AI 서버 호출)를 구현해야해. presigned URL과 전반적인 LiveKit구현과
> 동작방식에 대해 잘 몰라. 내가 놓치고 있는 걸 짚어주고 더 잘 프롬프팅하게 도와줘.
> 그리고 develop으로 옮기고 최신의 develop pull하셈.

develop 최신화부터 했다 (`d45fe95` → `6313b4e`, 28 커밋). PR1 은 develop 에 있었다.

그 뒤 코드를 훑고 낸 결론은 **"PR2 를 지금 이대로 시작하면 거의 확실히 동작하지 않는다"** 였다.
아래가 그 근거다.

---

## 1. 코드를 읽고 나온 문제 10개

심각한 순서로 정리했다. 번호는 이후 논의에서 계속 이 번호로 부른다.

### ① 저장소가 이 리포 어디에도 없다

`docker-compose.yml` / `.dev.yml` / `.prod.yml` 전부에 `minio` 서비스가 없고, `.env.example` 에
`RECORDING_S3_*` 가 없다. `application-local.yml` 의 `localhost:9000` 기본값은 아무도 안 띄운
주소다.

즉 **녹음 파일이 실제로 저장된 적이 한 번도 없을 가능성이 높다.** 지금 녹음을 걸면 LiveKit 이
업로드에 실패하고 `EGRESS_FAILED` 로 웹훅이 와서 `FAILED` 로 확정될 것이다. PR2 를 만들어도
변환할 파일이 없어 검증이 불가능하다.

### ② LiveKit Cloud 를 쓰므로 저장소가 공개 인터넷에 열려야 한다

`livekit-manual-test.md` 에 명시돼 있다 — LiveKit 은 로컬에 안 띄우고 Cloud 를 쓴다.
업로드 주체가 LiveKit Cloud 이므로 **LiveKit 이 우리 저장소에 인터넷으로 닿아야 한다.**
그런데 `infra/README.md` 기준 EC2 에 열린 포트는 80/443/22 뿐이다.

로컬 개발은 더 나쁘다. `localhost:9000` 은 LiveKit Cloud 에서 절대 안 보인다.

### ③ 업로드용 endpoint 와 presign 용 endpoint 가 달라야 한다

`RecordingStorageProperties.endpoint` **하나를 둘 다에 쓰고 있는데 요구가 정반대다.**

| | 쓰는 주체 | 필요한 주소 |
| --- | --- | --- |
| 업로드 | LiveKit Cloud (외부) | 공개 HTTPS |
| presign | `ai` 서버 (compose 네트워크 내부) | 내부 주소여도 된다 |

presigned URL 은 서명 대상에 `host` 가 들어가므로 발급 후 주소를 갈아끼울 수 없다.
→ 프로퍼티를 둘로 나누는 설계 결정이 필요하다. **ADR 감이다.**

> 이 판단은 뒤에서 뒤집힌다. 3절 참고.

### ④ `.ogg` 가 `ai` 서버 지원 확장자 목록에 없다 — 확정 버그

`ai/meetings/transcribe.py:35`:

```python
SUPPORTED_EXTENSIONS = {".mp3", ".mp4", ".mpeg", ".mpga", ".m4a", ".wav", ".webm"}
```

우리가 만드는 파일은 `.ogg` 다 (`LiveKitEgressClient.java:24`). Content-Type 폴백이 있지만
(`transcribe.py:48`) `"audio/ogg": ".webm"` 으로 컨테이너를 잘못 매핑하고, 애초에 MinIO 가
`audio/ogg` 를 돌려줘야만 동작한다. LiveKit 이 업로드 시 Content-Type 을 안 실으면 MinIO 기본값
`application/octet-stream` → 매핑 실패 → **400**.

whisper-1 은 실제로 `.ogg` 를 받는다. `ai` 쪽 수정이 필요하다.

### ⑤ 타임아웃이 충돌한다 — 확정 버그

| | 값 | 출처 |
| --- | --- | --- |
| 백엔드 read timeout | 200초 | `AiRestClientConfig.java:23` |
| `ai` 서버 최악 소요 | 다운로드 120 + 변환 300 = 420초 | `transcribe.py:25`, `ai/llm/client.py:45` |

백엔드가 먼저 끊는다. 게다가 `AiRestClientConfig` 는 `RestClientCustomizer` 라 **주입되는 모든
`RestClient.Builder`** 에 적용된다(그 클래스 주석에 그렇게 적혀 있다).

### ⑥ 25MB 상한 = 약 25~30분 녹음

`transcribe.py:32` 의 whisper 상한. 분할은 `ai` 설계문서 9장에서 범위 제외로 빠져 있다.

### ⑦ `objectKey` 가 정확히 뭔지 아무도 확인 안 했다

`LiveKitWebhookVerifier.java:87` 이 `FileInfo.getFilename()` 을 그대로 쓴다. 이 값이 버킷 상대
키인지, 버킷 포함인지, 컨테이너 로컬 절대경로인지 LiveKit 버전마다 다르다. 틀리면 presigned URL
은 정상 발급되고(서명은 계산만 하므로) 다운로드에서 조용히 404 가 난다.

### ⑧ 재시도 요구사항이 생각보다 무겁다

`spec/session-transcription.md:38`:

> 변환이 실패하거나 도중에 끊기면 다시 시도된다. **서버가 내려갔다 올라와도 마찬가지다.**

인메모리 `@Async` 로는 만족 못 한다. 또한 웹훅 스레드에서 동기로 부르면 안 된다 — 2xx 가 늦으면
LiveKit 이 같은 웹훅을 재전송한다.

### ⑨ 변환 결과를 저장할 곳이 없다

`utterance` 테이블이 없고 `minutes/StubSessionTranscriptReader` 가 "버리는 코드" 스텁으로 남아
있다. PR2 가 "호출까지"라면 응답을 받아서 버리게 되고, 성공했는지 확인할 방법이 없다.

### ⑩ AWS SDK 의존성이 없다

`backend/build.gradle` 에 S3 클라이언트가 없다.

---

## 2. 인터뷰 요청

> 놓치고 있는 것 중 내가 결정해야하는 부분을 한번에 하나씩 인터뷰해줘.

이후는 질문 하나 → 답 하나로 진행했다. 각 답이 다음 질문의 전제를 바꿨다.

---

## 3. 저장소 — ① ② ③ 이 한 줄기로 풀렸다

### Q1. 저장소가 실제로 어딘가에 떠 있나

**답: 아예 없다.** (리포에 없는 게 맞고, 아무도 띄운 적 없다)

→ ① 확정. 저장소 구축이 선행 작업이 됐다.

### Q2. 무엇으로 갈 것인가

전제를 먼저 못박았다 — **LiveKit Cloud 는 자체 파일 보관을 제공하지 않는다.** Egress 는 반드시
S3/GCS/Azure 중 하나로 업로드해야 하고, 업로드 주체가 LiveKit Cloud 라 공개 HTTPS 엔드포인트가
필수다. 선택지는 사실상 "EC2 에 MinIO + Caddy 노출" 과 "실제 AWS S3" 둘이었다.

**답: EC2 에 MinIO + Caddy 노출.**

### Q3. presigned URL 을 어느 주소로 서명할 것인가

여기가 ③ 을 정면으로 다룬 질문이다. 두 안을 이렇게 정리했다.

- **공개 HTTPS 하나로 통일** — `RecordingStorageProperties` 를 나눌 필요가 없어지고(③ 소멸),
  발급된 URL 을 사람이 브라우저·`curl` 로 바로 열어볼 수 있어 디버깅이 쉽다. 대신 서명된 URL 이
  공개망을 탄다(HTTPS 로 암호화되고 만료가 짧다).
- **업로드는 공개, presign 은 내부(`http://minio:9000`)** — 서명된 URL 이 compose 네트워크 밖으로
  안 나가 유출돼도 무용지물. 대신 endpoint 프로퍼티를 2개로 나누는 설계(ADR 감)가 필요하고,
  발급된 URL 을 사람이 열어볼 수 없어 문제 생길 때 원인 추적이 어렵다.

**답: 공개 HTTPS 하나로 통일.**

> **③ 이 여기서 소멸했다.** 처음엔 "프로퍼티를 나누는 ADR 감 설계 결정"이라고 봤는데, 공개
> 주소로 통일하기로 하면서 `RecordingStorageProperties` 를 **그대로 두고 `endpoint` 에 공개
> 주소만 넣으면** 되는 문제가 됐다. 이 브랜치에서 ADR 하나가 줄었다.

---

## 4. 범위 — 내가 권한 안이 채택되지 않았다

### Q4. PR 경계를 어떻게 할 것인가

저장소가 없다는 게 확인되면서 원래 PR2 의 전제가 무너졌다고 보고, **3개로 쪼개는 안을
권했다.**

| | 내용 |
| --- | --- |
| PR2a | 저장소 구축 + `objectKey` 실측 |
| PR2b | presigned URL 발급 |
| PR2c | `ai` 호출 + 저장 + 재시도 |

근거는 ① 과 ⑨ 때문에 원안대로 하면 머지해도 동작 확인이 안 된다는 것, 그리고 CLAUDE.md 의
"작은 단위로 나누고 매번 확인받는다" 였다.

**답: 원안 그대로 간다.**

> 내가 권한 안은 채택되지 않았다. 사용자의 판단이므로 그대로 진행하되, 원안의 경계가
> 모호해진 채 남으면 안 되므로 바로 다음 질문으로 확인했다.

### Q5. "원안"에 결과 저장이 들어가는가

**답: 넣는다 — 저장까지.** (단 `StubSessionTranscriptReader` 교체는 제외)

→ ⑨ 해소. 이번 작업은 **저장소 구축 + presign + `ai` 호출 + 저장** 이 한 PR 이 됐다.

---

## 5. 실행 방식 — ⑧ 에서 뜻밖의 이득이 나왔다

### Q6. 변환을 어떻게 돌릴 것인가

웹훅 스레드 동기 호출은 선택지에서 제외하고(LiveKit 재전송) 셋을 제시했다.

- **스케줄러 단독** — 웹훅은 상태만 찍고 즉시 200. 스케줄러가 미변환 건을 줍는다.
- `@Async` 즉시 + 스케줄러 보완 — 지연이 없는 대신 두 경로가 같은 녹음을 동시에 잡는 경쟁을
  막는 장치가 필요하다.
- `@Async` 만 — spec 의 재시도 문장을 같이 고쳐야 한다.

**답: 스케줄러 단독.**

근거로 덧붙인 것: spec 이 "서버가 내려갔다 올라와도"를 요구하는 이상 DB 상태 + 스케줄러는
어차피 필요하고, 그렇다면 `@Async` 를 겹치는 건 경쟁만 만든다. 변환이 수 분 걸리므로 스케줄러
주기(1분)의 지연은 체감되지 않는다.

### 그 결과 로컬 검증이 가능해졌다

논의 초반에는 "LiveKit Cloud 가 로컬 백엔드로 웹훅을 못 보내므로 로컬 E2E 는 불가능하고
ngrok 터널이 필요하다"고 판단했다. **그런데 트리거를 스케줄러로 정하고 나니 웹훅이 검증
경로에서 빠졌다.**

MinIO 에 오디오를 올려두고 `session_recording` 에 `COMPLETED` 행을 직접 넣으면 스케줄러가
주워 간다. presign → `ai` 호출 → 저장 → 절대 시각 환산까지 웹훅과 LiveKit 없이 로컬에서 전부
확인된다.

### Q7. 재시도를 언제 포기할 것인가

`ai` 서버 실패는 성격이 둘이라는 점을 먼저 짚었다 — **4xx 는 다시 해도 똑같고**(25MB 초과,
확장자 판별 실패), **5xx·타임아웃은 다시 하면 될 수도 있다**(GMS 장애, 서명 만료, 네트워크).

**답: 4xx 즉시 실패 확정 / 5xx·타임아웃은 N회 후 확정.**

구분하지 않으면 25MB 초과 파일을 N 번 더 내려받아 올리며 GMS 호출비와 시간을 버린다.

### Q10. 검증 방법 (실제로는 Q6 이후 확인용으로 물었다)

**답: DB 직접 주입으로 로컬 검증.** LiveKit 연동은 배포 후 별도 확인.

---

## 6. 25MB — SDK 시그니처를 확인하고 선택지가 하나 늘었다

⑥ 을 "받아들이거나 분할하거나" 둘로만 보고 있었는데, SDK 를 까 보고 세 번째가 나왔다.

`LiveKitEgressClient.java:36-37` 의 `null, null` 이 무슨 자리인지 `javap` 로 확인했다.

```
startRoomCompositeEgress(String, EncodedFileOutput, String,
                         EncodingOptionsPreset, EncodingOptions, boolean)
```

→ 두 `null` 은 `EncodingOptionsPreset`, `EncodingOptions` 자리이고, **오디오 비트레이트를
지정할 수 있다.**

| 비트레이트 | 25MB 로 커버되는 길이 |
| --- | --- |
| 128kbps (LiveKit 기본, 현재) | 약 27분 |
| 32kbps | 약 110분 |
| 24kbps | 약 145분 |

Opus 32kbps 는 회의 음성에 충분하다(음악이 아니고, whisper 는 내부적으로 16kHz 로
다운샘플링한다).

### Q8. 25MB 상한을 어떻게 할 것인가

**답: 녹음 비트레이트를 낮춘다.**

→ 분할 구현 없이 상한이 27분에서 110분으로 밀렸다. `LiveKitEgressClient` 한 곳만 바뀐다.

---

## 7. 타임아웃

### Q9. ⑤ 를 어떻게 풀 것인가

세 안을 제시하면서 한 가지를 덧붙였다 — **변환은 스케줄러 스레드에서 도므로 오래 매달려도
사용자에게 직접 영향이 없다. 반면 요약(`finalize`/`finalSummary`)은 회의 종료 시 사용자 요청
경로다.** 두 경로의 인내심이 달라야 한다.

**답: STT 전용 `RestClient` 분리.** (요약은 200초 유지)

전역으로 450초까지 올리면 GMS 가 먹통일 때 회의 종료 요청이 7분 넘게 요청 스레드를 점유한다.

---

## 8. 스키마

### Q11. 변환 상태와 재시도 횟수를 어디에 둘 것인가

`session_recording.status = COMPLETED` 는 "파일이 준비됐다"까지만 말한다. "변환했는가 / 몇 번
실패했는가"를 담을 곳이 필요하다.

**답: `session_transcription` 별도 테이블.**

spec 이 `session-recording.md` / `session-transcription.md` 로 나뉜 구조와 맞고,
`SessionRecording` 이 두 개의 상태머신을 갖지 않는다.

### Q12. 발화를 어떤 형태로 저장할 것인가

맥락을 하나 짚었다 — `ai/application/MeetingSummaryService.java:18` 에 **"세션별 STT 는 세션
하나당 텍스트 한 덩어리"** 라고 적혀 있어 회의록 생성에는 발화 단위가 필요 없다. 반면
`spec/session-transcription.md:24` 는 "발화마다 절대 시각이 저장되므로 정렬만으로 순서가
정해진다"를 보장하고, 책임 표에 **"대화로그 조회"** 가 백엔드 몫으로 잡혀 있다.

즉 발화 단위는 **아직 만들지 않은 조회 기능**을 위한 것이다.

**답: 발화 단위 테이블.** 나중에 JSON 을 풀어헤치는 마이그레이션을 하느니 지금 테이블로 둔다.

---

## 9. 도중에 일어난 일 — worktree 삭제

인터뷰 중간(Q8 즈음)에 작업하던 worktree
(`.claude/worktrees/livekit-webhook`)가 이 세션 밖에서 삭제됐다. 잃은 건 없었다 — 모든 커밋이
push 된 상태였고 그 worktree 에서는 develop 체크아웃과 읽기만 했다.

메인 체크아웃(`/home/gyunho/secome`)은 그 사이 develop 이 `acc78f1` 로 더 나가 있었고, **다른
세션의 미커밋 변경**(`docker-compose.yml` 수정, `backend/2026-07-29-stt-*.md` 2개)이 있어
건드리지 않기로 했다.

최종적으로 `origin/develop`(`acc78f1`) 기준으로 새 worktree 를 만들고
`feat/session-transcription` 브랜치에서 문서를 썼다.

---

## 10. 확정된 12개

| # | 항목 | 결정 |
| --- | --- | --- |
| 1 | 저장소 존재 | 없다 → 이번 작업에서 구축 |
| 2 | 저장소 종류 | EC2 에 MinIO + Caddy 공개 HTTPS 노출 |
| 3 | presign 주소 | 공개 HTTPS 하나로 통일 (③ 소멸) |
| 4 | 작업 범위 | 원안 그대로 한 PR |
| 5 | 결과 저장 | 포함 (스텁 교체는 제외) |
| 6 | 변환 실행 | 스케줄러 단독 |
| 7 | 재시도 포기 | 4xx 즉시 / 5xx 는 N회 |
| 8 | 25MB | 비트레이트 32kbps |
| 9 | 타임아웃 | STT 전용 `RestClient` 분리 |
| 10 | 검증 | DB 직접 주입으로 로컬 검증 |
| 11 | 변환 상태 | `session_transcription` 별도 테이블 |
| 12 | 발화 | `session_utterance` 별도 테이블 |

### 결정으로 없애지 못한 것

**⑦ `objectKey` 실측.** 로컬 검증은 우리가 key 를 직접 넣으므로 이 문제가 안 걸리고, 배포 후
실제 LiveKit 웹훅에서만 드러난다. 요약본 8절에 따로 절을 뒀다.

**저장소 공개 노출에 따른 위험.** 버킷 익명 읽기 차단이 설정에 반드시 들어가야 한다.

---

## 11. 남은 질문 하나

요약본 6절에 열어 뒀다.

> `PENDING` 행을 **웹훅이 만드는가, 스케줄러가 `COMPLETED` 녹음을 훑어 만드는가.**
> 후자면 웹훅 코드를 아예 안 건드려도 되고 변경 범위가 줄어든다.

**답(구현 착수 시점): 스케줄러가 만든다.** 두 방식의 차이는 결국 **일감을 이벤트에서 얻는가,
상태에서 얻는가** 하나였다. 이벤트는 한 번 지나가면 없어서, 생성이 빠진 녹음은 아무도 다시
보지 않고 그 손실이 무증상이다. 상태는 계속 남아 있어 몇 번이고 다시 후보가 된다. ⑥ 에서
실행을 상태 기반으로 정한 것과 같은 원리다.

웹훅 선언 방식의 실질 이점은 **대기열이 테이블로 보인다**는 것 하나였는데, 스케줄러를
등록·처리 2단계로 나누면 그것도 같이 얻는다. 요약본 3절 ⑬ 에 정리했다.
