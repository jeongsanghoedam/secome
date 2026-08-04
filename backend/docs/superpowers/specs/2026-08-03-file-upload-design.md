# 파일 업로드 설계와 남은 작업

- 날짜: 2026-08-03
- 브랜치: `feat/file-upload-379`
- 관련 ADR: [0015](../../adr/0015-support-package-for-shared-technical-ports.md) (`support` 패키지),
  [0016](../../adr/0016-public-upload-bucket-without-access-control.md) (익명 읽기 + 만료 없는 주소),
  [0013](../../adr/0013-outbound-port-for-external-systems.md) (아웃바운드 포트)

## 목표

사용자가 올린 파일을 MinIO 에 담고, 브라우저가 만료 없는 주소로 직접 읽게 한다.

적용 지점은 **둘**이다.

1. 프로젝트 대표 이미지 — 완료
2. 채팅 첨부 — 남음

**이번 범위가 아닌 것** (요구사항 정리 중에 빠진 것들)

| 안 하는 것 | 이유 |
| --- | --- |
| 회의 참고 파일 | 기존 `MeetingReferenceDocument`(문서 아카이브 참조)를 그대로 쓴다 |
| 사전 질문 첨부 | 외부 문서를 올리지 않기로 결정했다 |
| 기본 프로젝트 이미지 | 대표 이미지 미설정 시의 폴백 한 장. 업로드가 아니라 프론트가 처리한다 |
| 회원 프로필 이미지 | `member.profile_image_url` 은 소셜 로그인에서 받은 URL 그대로 둔다 |
| 파일 단위 접근 제어 | ADR 0016 |
| 고아 파일 청소 배치 | ADR 0016 |
| 바이러스 스캔 | 지금 할 이유가 없다 |

## 끝난 것

### `support/storage` — 저장소 포트 (`a5a2faf`)

`FileStorage`(포트) ← `MinioFileStorage`. `store` / `delete` / `publicUrl` 셋뿐이다.
버킷은 녹음(`rec`)과 분리된 `upload` 이고 **정책이 반대다** — 녹음은 익명 접근을 끊고 서명 주소로
열지만, 여기는 익명 읽기를 열고 서명하지 않는다. 이유는 ADR 0016.

- 저장된 객체에 `Cache-Control: public, max-age=31536000, immutable` 을 붙인다. 그래서
  **업로드마다 새 키를 써야 한다** — 같은 키에 덮어쓰면 낡은 파일이 1년간 남는다.
- DB 에는 주소가 아니라 `objectKey` 를 담는다. 주소에는 endpoint 와 버킷 이름이 섞여 있어서,
  저장해 두면 배포 환경을 옮길 때 과거 행이 전부 낡은 주소를 가리킨다.

### 프로젝트 대표 이미지 (`0a44fee`)

`PATCH /api/projects/{projectId}/image` (multipart, `image` 파트). **프로젝트 멤버 누구나.**
이미 있으면 새 파일로 바꾸고 옛 파일을 지운다. 옛 파일 삭제 실패는 로그만 남기고 유스케이스를
실패시키지 않는다(ADR 0013 의 "실패 표현은 그 실패가 유스케이스의 실패인지로 정한다").

- 저장 → DB → 옛 파일 삭제 순서. 저장이 먼저여야 DB 가 없는 파일을 가리키지 않고, 삭제가
  마지막이어야 아직 참조 중인 파일을 지우지 않는다.
- 키는 `projects/{projectId}/image/{uuid}.{ext}`.
- `GET /api/projects/{projectId}` 응답에 `imageUrl` 이 붙는다. 미설정이면 `null`.
- png·jpeg·webp 만, 5MB 까지. **SVG 는 없다** — 우리 파일은 앱과 같은 도메인에서 저장된
  `Content-Type` 으로 내려오므로, SVG 를 이미지로 인정하면 업로드가 우리 오리진에서 실행되는
  스크립트가 된다.

### `support/media/ImageType` — 형식 판별 분리 (`6535fd4`)

판별(기술)은 `support`, 허용 목록(정책)은 도메인. `chat` 이 `project` 를 import 할 수 없어서
갈랐다 — `project/application` 이 이미 `chat/application` 을 쓰고 있어 반대 방향은 순환이다.

## 남은 작업 1 — 채팅 첨부

### 전송 경로: HTTP 한 번으로 끝낸다

```
POST /api/chatrooms/{chatRoomId}/messages   (multipart: file 필수, content 선택)
  → 방 멤버 검증 → 파일 저장 → ChatMessage 저장 → 커밋 후 /topic 브로드캐스트
```

텍스트는 지금처럼 WS(`/app/chatrooms/{id}`)로 간다. 보내는 경로가 둘로 갈리지만 **전송 수단이
실제로 다르고**(multipart 는 STOMP 로 못 보낸다), 브로드캐스트 페이로드는 `ChatMessageResult`
하나로 같다 — 그게 같아야 프론트가 한 방식으로 병합한다.

**버린 대안 — 2단계(업로드해서 키를 받고 WS 로 보낸다).** 클라이언트가 WS 로 임의의 키를 보낼 수
있어서 "이 키가 이 사람이 이 방에 올린 것인가"를 서버가 다시 검증해야 하고, 올리기만 하고 안
보내면 고아 파일이 생긴다. 한 번에 끝내면 저장과 메시지가 한 트랜잭션이라 둘 다 사라진다.

### 스키마

```sql
ALTER TABLE chat_message ALTER COLUMN content DROP NOT NULL;
ALTER TABLE chat_message ADD COLUMN attachment_key          VARCHAR(255);
ALTER TABLE chat_message ADD COLUMN attachment_name         VARCHAR(255);
ALTER TABLE chat_message ADD COLUMN attachment_content_type VARCHAR(100);
```

메시지당 첨부는 **1개**. 별도 테이블을 두지 않은 이유는 지금 조인과 커서 페이지네이션의 첨부
수집을 늘릴 이유가 없기 때문이다. N개가 필요해지면 테이블로 옮기는 마이그레이션이 한 번 더
들어간다.

파일 크기 컬럼은 두지 않는다. 지금 쓸 곳이 없다.

### 도메인

`ChatMessage.send()` 의 불변식을 **"content 와 첨부 중 최소 하나"** 로 바꾼다. 지금은 content 가
`NOT NULL` + blank 금지라 파일만 보내는 메시지가 만들어질 수 없다. 텍스트 전용과 첨부용 정적
팩토리를 나눈다.

WS 텍스트 경로의 `ChatMessageRequest.@NotBlank` 는 그대로 둔다 — 텍스트 메시지에 본문이 없을
이유는 없다.

`chat/domain/ChatAttachment` (값 객체, 20MB 상한):

| 종류 | 판별 | 저장 `Content-Type` | 브라우저 |
| --- | --- | --- | --- |
| 이미지 | `ImageType.sniff` (magic byte) | `image/png` 등 | 인라인 미리보기 |
| 문서 | 확장자 허용 목록 | `application/octet-stream` | 내려받기 |

허용 확장자: `pdf` `doc` `docx` `xls` `xlsx` `ppt` `pptx` `txt` `csv` `md` `hwp`

**문서를 확장자로 보는 이유.** magic byte 로 판별할 수 없다 — docx·xlsx·pptx 는 ZIP(`PK\x03\x04`)
이라 임의의 zip 과 구분되지 않고, txt·csv·md 는 시그니처가 아예 없다.

**그래도 안전한 이유.** 위험은 바이트가 아니라 **저장된 `Content-Type`** 에서 온다 — 브라우저는
그 값대로 해석한다. 문서의 저장 타입을 우리가 `octet-stream` 으로 고정하면, 확장자를 위조해
HTML 을 `.txt` 로 올려도 실행되지 않는다. 즉 확장자는 "무엇을 받을지"만 결정하고 "어떻게
해석될지"는 결정하지 않는다. 원래 타입은 `attachment_content_type` 에 담아 프론트가 아이콘을
고르는 데만 쓴다.

### 저장 키와 파일명

키는 `chat/{chatRoomId}/{uuid}.{ext}`. **원본 파일명을 키에 넣지 않는다** — 경로 조작과 URL
인코딩 문제가 따라온다. 원본 파일명은 `attachment_name` 컬럼에 담고, 다운로드할 때의 파일명은
프론트가 `<a download="원본이름">` 으로 정한다. 파일이 앱과 같은 오리진이라 그 속성이 동작한다.

### 응답

`ChatMessageResult` 에 `attachmentUrl` · `attachmentName` · `attachmentContentType` 을 더한다.
WS 브로드캐스트와 REST 과거 내역이 같은 record 를 쓰므로 한 곳만 고치면 양쪽이 맞는다.

### 열린 결정 — PDF 를 인라인으로 볼지

지금 계획대로면 PDF 도 `octet-stream` 이라 브라우저에서 바로 못 보고 내려받는다. PDF 만
`application/pdf` 로 저장하면 인라인으로 열리고, 최신 브라우저의 PDF 뷰어는 샌드박스라 우리
오리진을 건드리지 못해 위험이 낮다. 예외를 하나 두는 것이라 **기본은 `octet-stream` 으로 두고,
필요해지면 그때 추가한다.**

## 버킷 정책을 직접 쓴다

`docker-compose*.yml` 의 `minio-init` 은 `mc anonymous set download` 를 쓰지 않고 정책 JSON 을
직접 만들어 `mc anonymous set-json` 으로 적용한다. **`s3:GetObject` 만 준다.**

`download` 는 mc 버전에 따라 `s3:ListBucket` 까지 열어 줄 수 있고, 그러면 키를 몰라도 파일
목록을 훑을 수 있다 — "추측 불가한 키가 유일한 보호막"이라는 이 설계의 전제가 환경마다 달라진다.
확인해야 하는 상태로 두는 대신 못 박았다.

`entrypoint` 를 문자열에서 리스트로 바꾼 이유는 정책 JSON 때문이다. 문자열이면 compose 가
따옴표로 단어를 나눠서 JSON 의 `"` 가 인자를 끊는다. `set -e` 를 넣어 `&&` 체인이 하던 fail-fast
를 유지했다.

로컬에서 이 정책(`GetObject` 만)을 적용한 상태로 익명 `?list-type=2` 가 `AccessDenied` 인 것을
확인했다. `mc anonymous set-json` 호출 자체는 컨테이너를 띄워 봐야 검증된다.

## 배포 선행 조건 (백엔드 코드 밖)

**이 셋이 없으면 머지해도 동작하지 않는다.**

### 1. 크리덴셜에 `FILE_S3_*` 추가 — 없으면 앱이 아예 뜨지 않는다

dev·prod 는 기본값이 없다(`application-prod.yml` 은 `${FILE_S3_BUCKET}`, compose 는 `:?`).

```
FILE_S3_ENDPOINT=https://i15e105.p.ssafy.io    # 브라우저가 그대로 여는 공개 주소
FILE_S3_BUCKET=upload-dev                      # prod 는 upload
FILE_S3_ACCESS_KEY=<RECORDING_S3_ACCESS_KEY 와 같은 값>
FILE_S3_SECRET_KEY=<RECORDING_S3_SECRET_KEY 와 같은 값>
```

### 2. Caddy 라우트 — 없으면 파일이 브라우저에서 안 보인다

블록은 `infra/README.md` 의 "업로드 파일 저장소 라우트" 에 그대로 적어 두었다. dev·prod 버킷
이름이 달라야 하고(`upload` / `upload-dev`), `/upload*` 로 쓰면 `/upload-dev` 까지 삼킨다.

prod 는 `secome-minio` 컨테이너 자체가 아직 안 떠 있다(`infra/README.md` 의 "아직 정리되지 않은 것").

### 3. 배포 후 한 번 확인

정책은 `minio-init` 이 못 박지만, 실제로 적용됐는지는 한 번 봐야 한다.

```bash
curl -sI "https://i15e105.p.ssafy.io/upload-dev/<키>"          # 200 이어야 한다
curl -s  "https://i15e105.p.ssafy.io/upload-dev/?list-type=2"  # AccessDenied 여야 한다
```

앞이 403 이면 정책이 안 걸린 것이고, 뒤에서 키 목록이 나오면 `mc anonymous set-json` 이
의도대로 적용되지 않은 것이다.

## 정리해야 할 것

- **AGENTS.md 의 마이그레이션 타임스탬프 문구가 낡았다.** 문서는 UTC 라고 하는데, develop 의
  `chore: 소프트 딜리트 마이그레이션 이름을 한국 시간 기준으로 맞춘다` 가 KST 로 통일했다.
  이 브랜치의 `V20260803173500__add_project_image.sql` 도 KST 다.
- ADR 0015·0016 이 `Proposed` 다. 머지 시점에 `Accepted` 로 올릴지 정한다.
