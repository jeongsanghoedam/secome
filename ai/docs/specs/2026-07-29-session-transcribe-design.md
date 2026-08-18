# 세션 녹음 STT 변환 API 설계

작성일: 2026-07-29

## 1. 계약 (확정)

```
POST /ai/meetings/session-transcribe
Content-Type: application/json
```

**요청**

```json
{ "audioUrl": "<서명된 URL>", "language": "ko" }
```

| 필드 | 타입 | 필수 | 기본값 | 설명 |
| --- | --- | --- | --- | --- |
| `audioUrl` | string | O | — | 스토리지의 서명된(pre-signed) 오디오 URL. AI 서버가 직접 내려받는다 |
| `language` | string | X | `"ko"` | ISO-639-1. 빈 문자열이면 whisper 가 자동 판별한다 |

**응답**

```json
{
  "utterances": [
    { "startSeconds": 0.0, "endSeconds": 4.2, "text": "안녕하세요, 오늘 회의를 시작하겠습니다." }
  ]
}
```

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `utterances[].startSeconds` | number | 구간 시작 (녹음 시작 기준 초, 소수 2자리) |
| `utterances[].endSeconds` | number | 구간 끝 |
| `utterances[].text` | string | 해당 구간의 텍스트 (앞뒤 공백 제거) |

## 2. 동작

```
백엔드 ──JSON──▶ POST /ai/meetings/session-transcribe
                     │
                     │ ① audioUrl 에서 오디오 스트리밍 다운로드
                     │    (SpooledTemporaryFile — 5MB 초과분은 디스크로)
                     ▼
                  스토리지 (서명된 URL)
                     │
                     │ ② multipart 로 재업로드
                     ▼
        GMS /audio/transcriptions
          model=whisper-1, response_format=verbose_json, language=ko
                     │
                     │ ③ segments[] → utterances[] 매핑
                     ▼
백엔드 ◀── { "utterances": [...] }
```

### 왜 `verbose_json` 인가

기본 `json` 은 `{"text": "..."}` 만 준다. 타임스탬프(`startSeconds`/`endSeconds`)를 얻으려면
`verbose_json` 이 필수다. 이 값은 **호출자가 고르지 않고 서버가 고정**한다 — 응답 형식이
`utterances` 로 고정이므로 다른 값은 의미가 없다.

매핑은 이름만 바꾸는 수준이다.

| whisper `verbose_json` | 응답 |
| --- | --- |
| `segments[].start` | `startSeconds` |
| `segments[].end` | `endSeconds` |
| `segments[].text` | `text` (앞의 공백 제거) |

`segments` 의 나머지 필드(`tokens`, `avg_logprob`, `no_speech_prob` 등)는 버린다.

### 화자 정보는 없다

whisper-1 은 화자 분리(diarization)를 하지 않는다. `segments` 는 "누가 말했나" 가 아니라
**시간으로 잘린 구간**이다. `utterances` 라는 이름이 발화자별 묶음처럼 읽히지만 그렇지 않다.

화자를 알아야 하면 LiveKit 에서 참가자 트랙을 따로 녹음해 각각 이 API 를 호출하고,
백엔드가 화자 이름을 붙이는 방식이 된다. 이번 범위 밖이다.

## 3. 파일 구성

경로가 `/ai/meetings/...` 이므로 새 기능 폴더를 만들지 않고 기존 `meetings/` 에 넣는다.

```text
ai/
  ├ meetings/
  │   ├ router.py        # (수정) session-transcribe 엔드포인트 추가
  │   ├ schemas.py       # (수정) 요청/응답 DTO 3개 추가
  │   └ transcribe.py    # (신규) 다운로드 + STT 호출 + 매핑
  ├ llm/client.py        # (수정) transcribe_audio() 추가
  ├ core/config.py       # (수정) GMS_TRANSCRIPTION_URL, STT_MODEL
  └ requirements.txt     # 변경 없음 (multipart 를 보내기만 하므로 python-multipart 불필요)
```

### 왜 `service.py` 가 아니라 `transcribe.py` 인가

`meetings/service.py` 는 요약 프롬프트 조립 전담이다(`AIGENTS.md` 규칙 4). STT 는
프롬프트가 없는 별개 관심사라 섞으면 파일의 목적이 흐려진다. `documents/catalog.py` 가
같은 이유로 분리돼 있는 선례를 따른다.

### `python-multipart` 가 필요 없는 이유

이 패키지는 FastAPI 가 들어오는 multipart 요청을 **파싱**할 때 필요하다. 이 API 는
JSON 을 받고 multipart 를 **보내기만** 하므로 httpx 만으로 충분하다.

## 4. 구현 시 주의점

### whisper 는 파일 이름의 확장자로 포맷을 판별한다

확장자 없는 이름으로 올리면 `Invalid file format` 이 난다. 그래서 업로드할 파일 이름을
아래 순서로 정한다.

1. `audioUrl` 경로의 확장자 (`.mp3` `.mp4` `.mpeg` `.mpga` `.m4a` `.ogg` `.wav` `.webm`)
2. 없으면 다운로드 응답의 `Content-Type` 에서 역추적 (`audio/mpeg` → `.mp3` 등)
3. 둘 다 실패하면 `400` — URL 에 확장자를 넣어 달라고 안내한다

### 기존 `GMS_HEADERS` 를 재사용하지 않는다

`llm/client.py` 의 `GMS_HEADERS` 에는 `Content-Type: application/json` 이 박혀 있다.
multipart 의 `Content-Type` 은 boundary 를 포함해야 하고 httpx 가 직접 만들어야 하므로,
인증 헤더만 담은 `GMS_AUTH_HEADERS` 를 따로 둔다.

### 메모리

회의 녹음은 수십 MB 다. `tempfile.SpooledTemporaryFile(max_size=5MB)` 로 받아
초과분은 디스크로 흘린다. 다운로드도 `httpx.stream` 으로 청크 단위로 읽는다.

## 5. 오류 처리

| 상황 | 응답 |
| --- | --- |
| `audioUrl` 이 http/https 가 아님 | `400` — httpx 가 어차피 못 열지만, 여기서 막아야 502 대신 원인이 드러난다 |
| 다운로드 실패 (403 만료 서명, 404, 타임아웃) | `502` + `"녹음 파일을 내려받지 못했습니다."` (서버 로그에 상태코드·URL) |
| 확장자 판별 실패 | `400` + 확장자를 포함해 달라는 안내 |
| 파일이 25MB 초과 | `400` — whisper 의 상한이다. 다운로드 후 크기를 먼저 재서 명확한 메시지를 준다 |
| GMS 호출 실패 / whisper 4xx | `502` + `"STT 변환 중 오류가 발생했습니다."` (whisper 응답 본문을 로그에 남긴다) |
| 변환은 됐지만 `segments` 가 빔 | `200` + `{"utterances": []}`. `text` 만 온 경우는 전체 길이를 한 구간으로 담는다 |

타임아웃은 다운로드 120초, 변환 300초다.

## 6. 인증 / 인가

DB 에 접근하지 않으므로 `memberId` / `projectId` 를 받지 않는다.
`AIGENTS.md` 5장의 멤버십 검증은 DB 접근 경로에만 적용된다.

## 7. 알려진 공백 — SSRF

**`audioUrl` 은 요청 본문으로 들어오는 값이고, AI 서버가 그 주소를 그대로 fetch 한다.**
호출자가 내부망 주소를 넣으면 AI 서버를 대리인으로 삼아 내부 자원을 긁을 수 있다.
운영이 EC2 라 `http://169.254.169.254/`(인스턴스 메타데이터)가 실제 표적이 된다.

지금은 스킴 검사(http/https)만 하고 호스트 제한은 두지 않는다. 확정된 계약을 그대로
구현하기로 했기 때문이다. 현재 방어선은 `AIGENTS.md` 5장의 전제 하나뿐이다 —
**AI 서버는 백엔드 내부망에서만 접근 가능해야 한다.**

보완이 필요해지면 허용 호스트 접두사를 환경변수(`STT_ALLOWED_AUDIO_HOSTS`)로 받아
검사하는 방식이 가장 작다. 별도 작업으로 남긴다.

## 8. 검증 방법

`ai/` 에는 자동화 테스트가 없다. 기존 기능들과 같이 수동 검증한다.

1. 서버 기동: `uvicorn main:app --reload --port 7777`
2. `/docs` 에 `POST /ai/meetings/session-transcribe` 와 `utterances` 응답 스키마가 뜨는지 확인
3. 짧은 한국어 녹음을 공개 URL 이나 서명된 URL 에 올리고 호출

   ```bash
   curl -X POST http://localhost:7777/ai/meetings/session-transcribe \
     -H "Content-Type: application/json" \
     -d '{"audioUrl":"https://.../sample.m4a","language":"ko"}'
   ```
   → `utterances` 가 2개 이상, `startSeconds` 가 증가, `text` 에 앞 공백이 없는지 확인
4. 만료된/없는 URL → `502`, 서버 로그에 상태코드
5. `audioUrl` 을 `ftp://...` → `400`
6. 확장자 없는 URL 이고 `Content-Type` 도 오디오가 아니면 → `400`

## 9. 범위에서 제외

- **백엔드(Spring) 연동** — AI 서버 엔드포인트까지가 범위다
- **녹음 파일 생성/업로드**(LiveKit egress → 스토리지) — 백엔드 작업
- **25MB 초과 녹음 분할 변환** — 긴 회의에서 실제로 걸릴 제약이지만 별도 작업
- **화자 분리** — whisper-1 이 제공하지 않는다
- **호스트 허용 목록** — 7장 참고
- **변환 결과 저장** — AI 서버는 저장하지 않는다 (`AIGENTS.md` 1장)
- **`ai/` 에 pytest 도입** — 수동 검증으로 가기로 결정
