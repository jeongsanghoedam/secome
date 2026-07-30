# LiveKit Cloud 수동 테스트 가이드

이 프로젝트는 LiveKit을 로컬에 안 띄우고 **LiveKit Cloud**를 그대로 쓴다. 자동화 테스트
(`MeetingEndServiceTest` 등)는 `RoomServiceClient`를 전부 mock 처리하기 때문에, 실제
LiveKit room이 제대로 생기고·유지되고·지워지는지는 **이 문서의 수동 테스트로만 확인된다.**
회의/LiveKit 관련 기능에 새 시나리오(녹화, 화면공유, 강퇴 등)가 생기면 아래
"시나리오" 밑에 섹션을 계속 추가한다. **공통 준비 / Swagger 사용법 / 문제 생기면**은
시나리오와 무관하게 공용이라 맨 위·아래에 고정.

명령어는 Windows PowerShell 기준. LiveKit Cloud 접속 정보는 `.env`(`LIVEKIT_URL`/
`LIVEKIT_API_KEY`/`LIVEKIT_API_SECRET`) 참고.

## 공통 준비

### 1. 환경 확인

- `.env`에 `LIVEKIT_URL`/`LIVEKIT_API_KEY`/`LIVEKIT_API_SECRET`이 채워져 있는지 확인
  (LiveKit Cloud 프로젝트 Settings > Keys 값과 동일해야 함). LiveKit을 로컬에 띄울 필요
  없음 — `docker-compose.yml`엔 postgres만 있음.
- 로컬 DB 스키마가 최신 엔티티와 안 맞을 수 있음 (아래 "문제 생기면" 참고). 의심되면 먼저
  `backend/src/main/resources/application-local.yml`의 `spring.jpa.hibernate.ddl-auto`를
  `create`로 바꾸고 한 번 재기동해서 스키마를 새로 만드는 게 제일 빠름.

### 2. DB 실행

```powershell
docker compose up -d postgres
```
(리포 루트에서 실행. 서비스 이름은 `postgres`, 오타로 `postgre` 등으로 치면 "no such service" 남)

### 3. 백엔드 실행

`backend` 폴더에서 (기본 프로파일이 `local`이라 옵션 불필요):
```powershell
./gradlew bootRun
```
이 창은 서버가 떠 있는 동안 계속 점유되니, **이후 명령은 전부 새 터미널 창**에서 실행.
베이스 URL: `http://localhost:8080/api`

### 4. OAuth 없이 JWT 발급

구글 로그인 없이 테스트용 토큰을 뽑는 전용 테스트가 이미 있음 (`@Tag("manual")`이라 일반
`test`엔 안 걸리고 `manualTest`로만 실행됨):
```powershell
./gradlew manualTest --tests "com.ssafy.secome.global.TokenMintTest"
```
**주의**: Gradle은 기본적으로 `println` 출력을 콘솔에 안 보여준다. 토큰은
`build/test-results/manualTest/TEST-com.ssafy.secome.global.TokenMintTest.xml`의
`<system-out>` 안에 있거나, `build/reports/tests/manualTest/classes/...TokenMintTest.html`을
열어서 확인. (`--info` 옵션을 붙이면 콘솔에도 뜸.)

`memberId=1`(host로 쓸 것), `memberId=2`(participant), `memberId=999`(미초대 시나리오용)
토큰이 나온다. **30분 뒤 만료**이니 시간 지나면 다시 발급.

```powershell
$token1 = "<memberId=1 토큰>"
$token2 = "<memberId=2 토큰>"
```

---

## 시나리오: 회의 생성 → 입장(join) → 종료(end) 정상 흐름

### 1) 프로젝트 생성 (member 1 = leader)

```powershell
$body = @{
    projectName      = "e2e-test"
    interviewAnswers = @(@{ questionKey = "q1"; answerText = "a1" })
} | ConvertTo-Json -Depth 5

$params = @{
    Uri         = "http://localhost:8080/api/projects"
    Method      = "Post"
    Headers     = @{ Authorization = "Bearer $token1" }
    ContentType = "application/json"
    Body        = $body
}
Invoke-RestMethod @params
```
**예상 결과**: `projectId`, `projectName`, `role: LEADER` 등이 담긴 JSON. 여기서 `projectId`
확보 (보통 `1`, 첫 실행이면).

### 2) member 2를 프로젝트원으로 추가

**주의**: 현재 프로젝트 패키지에 "멤버 초대" API가 없다. 프로젝트 생성 시 leader만 자동으로
`project_member`에 들어가므로, 회의 생성이 요구하는 "호스트 외 참가자 최소 1명"을 채우려면
지금은 DB에 직접 넣어야 한다.
```powershell
docker exec -it secome-postgres psql -U secome -d secome -c "INSERT INTO project_member (project_id, member_id, role, joined_at) VALUES (<projectId>, 2, 'MEMBER', now());"
```
**예상 결과**: `INSERT 0 1`

### 3) 회의 생성

`startAt`은 미래 시각으로 지정 (세션을 아직 안 잡은 상태에서 `startAt`이 과거면 `/join`이
바로 "이미 끝남" 판정됨 — `totalMinutes=0`이라 `endAt == startAt`이기 때문).
```powershell
$body = @{
    projectId            = <projectId>
    title                = "e2e test"
    startAt              = "2026-07-23T10:00:00Z"
    participantMemberIds = @(2)
} | ConvertTo-Json -Depth 5

$params = @{
    Uri         = "http://localhost:8080/api/meetings"
    Method      = "Post"
    Headers     = @{ Authorization = "Bearer $token1" }
    ContentType = "application/json"
    Body        = $body
}
$meeting = Invoke-RestMethod @params
$meeting
```
**예상 결과**: `id`(meetingId), `participants: [{memberId=1, role=HOST}, {memberId=2, role=PARTICIPANT}]`.
`$meeting.id`로 이후 단계에서 재사용.

### 4) host로 `/join` — 실제 LiveKit room 생성 트리거

```powershell
$params = @{
    Uri     = "http://localhost:8080/api/meetings/$($meeting.id)/join"
    Method  = "Post"
    Headers = @{ Authorization = "Bearer $token1" }
}
Invoke-RestMethod @params
```
**예상 결과**: `meetingId`, `livekitUrl`, `accessToken`.

**LiveKit Cloud에서 확인**: https://cloud.livekit.io 로그인 → 프로젝트 선택 → 왼쪽 사이드바
**Sessions** → room 이름이 meetingId로 된 세션이 참가자 1명과 함께 떠 있는지 확인. 대시보드
반영에 몇 초 정도 지연이 있을 수 있음 (폴링 주기 + 첫 HTTPS 요청 콜드 스타트).

### 5) host로 `/end`

```powershell
$params = @{
    Uri     = "http://localhost:8080/api/meetings/$($meeting.id)/end"
    Method  = "Post"
    Headers = @{ Authorization = "Bearer $token1" }
}
Invoke-RestMethod @params
```
**예상 결과**: `status: ENDED`, `endedAt` 채워짐.

**LiveKit Cloud 재확인**: Sessions 탭 새로고침 → 방금 그 세션 상태가 `closed`로 바뀌었는지
확인 — 이게 이번 수동 테스트의 핵심 검증 지점(자동화 테스트는 다 mock이라 실제 삭제는 여기서만
확인됨).

**DB 확인** (선택):
```powershell
docker exec -it secome-postgres psql -U secome -d secome -c "SELECT id, end_started_at, ended_at, version FROM meeting WHERE id=$($meeting.id);"
```
**예상 결과**: `end_started_at`, `ended_at` 둘 다 채워짐, `version = 2`
(선점 저장 1회 + 완료 저장 1회 = `@Version` 2 증가, ADR 0005 설명대로).

---

## 시나리오: 종료 관련 엣지 케이스

위 정상 흐름 시나리오에서 만든 `$meeting`(이미 종료됨)을 그대로 이어서 씀.

에러 응답을 편하게 보려고 헬퍼 함수 하나 정의:
```powershell
function Invoke-Safe($uri, $token) {
    try {
        Invoke-RestMethod -Uri $uri -Method Post -Headers @{ Authorization = "Bearer $token" }
    } catch {
        Write-Host "Status:" $_.Exception.Response.StatusCode.value__
        Write-Host "Body:" $_.ErrorDetails.Message
    }
}
```

### 1) 같은 회의에 `/end` 재호출

```powershell
Invoke-Safe "http://localhost:8080/api/meetings/$($meeting.id)/end" $token1
```
**예상 결과**: `Status: 404` (이미 종료된 회의 = `MEETING_NOT_FOUND`)

### 2) non-host(member2)로 `/end`

이미 끝난 회의로 테스트하면 "이미 종료됨" 체크가 호스트 체크보다 먼저 걸려서 **무조건 404**가
나온다 (`MeetingEndService.end()`의 체크 순서: 종료 여부 → 호스트 여부). 403을 제대로 보려면
**아직 안 끝난 새 회의**가 필요:
```powershell
$body2 = @{
    projectId            = <projectId>
    title                = "e2e test 2"
    startAt              = "2026-07-23T10:00:00Z"
    participantMemberIds = @(2)
} | ConvertTo-Json -Depth 5
$params2 = @{
    Uri = "http://localhost:8080/api/meetings"; Method = "Post"
    Headers = @{ Authorization = "Bearer $token1" }; ContentType = "application/json"; Body = $body2
}
$meeting2 = Invoke-RestMethod @params2

Invoke-Safe "http://localhost:8080/api/meetings/$($meeting2.id)/end" $token2
```
**예상 결과**: `Status: 403` (`AUTH_005`)

### 3) 종료된 회의에 `/join` 재시도

```powershell
Invoke-Safe "http://localhost:8080/api/meetings/$($meeting.id)/join" $token1
```
**예상 결과**: `Status: 404`

---

<!-- 새 시나리오는 이 아래에 "## 시나리오: ..." 형식으로 추가. 공통 준비/Swagger/문제
생기면 섹션은 맨 위·아래 고정이라 그대로 재사용하면 됨. -->

## 시나리오: 참가자 현황 조회 (GET /connected-members)

**주의**: `/join`은 서버가 LiveKit AccessToken을 발급해줄 뿐, 그 자체로 LiveKit room에
"연결"되는 게 아니다 — `ConnectedMemberServiceTest` 등 자동화 테스트는 `RoomServiceClient`를
mock 처리하기 때문에, **실제로 role/mic/cam이 정확히 채워지는지는 진짜 미디어 클라이언트가
그 토큰으로 연결해야만 확인된다.** REST 호출만으로는 "아무도 없음(빈 배열)"과 "403" 케이스만
검증 가능하고, 나머지는 LiveKit이 공식 제공하는 브라우저 테스트 클라이언트
(https://meet.livekit.io)로 실제 접속해야 한다.

공통 준비의 `$token1`(host), `$token2`(participant), `$token999`(비프로젝트멤버)를 그대로 쓴다.
공통 준비엔 `$token1`/`$token2` 할당만 예시로 나와 있으니, `$token999 = "<memberId=999 토큰>"`도
같은 패턴으로 하나 더 할당해둔다.

### 1) 새 회의 생성 (REST만으로 검증 가능한 케이스용)

```powershell
$body = @{
    projectId            = <projectId>
    title                = "participants test"
    startAt              = "2026-07-23T10:00:00Z"
    participantMemberIds = @(2)
} | ConvertTo-Json -Depth 5

$params = @{
    Uri         = "http://localhost:8080/api/meetings"
    Method      = "Post"
    Headers     = @{ Authorization = "Bearer $token1" }
    ContentType = "application/json"
    Body        = $body
}
$meeting3 = Invoke-RestMethod @params
$meeting3.id
```

### 2) 아무도 join 안 한 상태에서 조회 → 빈 배열

```powershell
$params = @{
    Uri     = "http://localhost:8080/api/meetings/$($meeting3.id)/connected-members"
    Method  = "Get"
    Headers = @{ Authorization = "Bearer $token1" }
}
Invoke-RestMethod @params
```
**예상 결과**: `connectedMembers: []` (LiveKit room 자체가 아직 없음 → 404를 빈 리스트로 취급)

### 3) 프로젝트 멤버가 아닌 계정으로 조회 → 403

```powershell
function Invoke-SafeGet($uri, $token) {
    try {
        Invoke-RestMethod -Uri $uri -Method Get -Headers @{ Authorization = "Bearer $token" }
    } catch {
        Write-Host "Status:" $_.Exception.Response.StatusCode.value__
        Write-Host "Body:" $_.ErrorDetails.Message
    }
}

Invoke-SafeGet "http://localhost:8080/api/meetings/$($meeting3.id)/connected-members" $token999
```
**예상 결과**: `Status: 403`, `Body`의 `code`가 `MEETING_004`
(`token999`는 프로젝트 멤버로 추가된 적이 없으므로 — 회의 초대 여부가 아니라 "같은 프로젝트
멤버인지"로 인가하기로 한 결정)

### 4) host로 `/join` → accessToken 발급

```powershell
$params = @{
    Uri     = "http://localhost:8080/api/meetings/$($meeting3.id)/join"
    Method  = "Post"
    Headers = @{ Authorization = "Bearer $token1" }
}
$join1 = Invoke-RestMethod @params
$join1.livekitUrl
$join1.accessToken
```

### 5) meet.livekit.io로 host를 실제 연결

1. 브라우저로 https://meet.livekit.io 접속
2. "Connect using a LiveKit Server URL and a Token" (또는 Custom/Advanced 옵션)을 선택 —
   room 이름을 직접 입력해 자체 토큰을 발급받는 기본 모드가 아니라, **위에서 받은
   `livekitUrl`/`accessToken`을 그대로 붙여넣는 모드**를 써야 한다. 이 프로젝트가 발급한
   토큰(`identity` = memberId, `attributes.role` 포함)을 그대로 써야 API 응답이 실제
   `memberId`/`role`과 일치하는지 확인할 수 있다.
3. 접속 후 마이크는 켜고 카메라는 끈 상태로 둔다 (mic=on, cam=off 조합으로 확인할 것)

### 6) participant도 같은 방식으로 연결

```powershell
$params = @{
    Uri     = "http://localhost:8080/api/meetings/$($meeting3.id)/join"
    Method  = "Post"
    Headers = @{ Authorization = "Bearer $token2" }
}
$join2 = Invoke-RestMethod @params
$join2.accessToken
```
meet.livekit.io 새 탭(또는 시크릿 창)에서 `$join2.accessToken`으로 접속, 이번엔 마이크
끄고 카메라 켠 상태로 둔다 (mic=off, cam=on — host와 반대 조합으로 뒤바뀌어 매핑되는
버그가 없는지 구분).

### 7) 조회 — 실제 role/mic/cam/connectedAt 확인

```powershell
$params = @{
    Uri     = "http://localhost:8080/api/meetings/$($meeting3.id)/connected-members"
    Method  = "Get"
    Headers = @{ Authorization = "Bearer $token1" }
}
Invoke-RestMethod @params | ConvertTo-Json -Depth 5
```
**예상 결과**: `connectedMembers` 배열에 2명 —
- `memberId=1`, `role="HOST"`, `micEnabled=true`, `camEnabled=false`, `name`/`email`/`profileUrl`이
  `member` 테이블의 실제 값과 일치
- `memberId=2`, `role="PARTICIPANT"`, `micEnabled=false`, `camEnabled=true`, `name`/`email`/`profileUrl`이
  `member` 테이블의 실제 값과 일치
- 둘 다 `connectedAt`이 join한 시각 근처의 ISO-8601 문자열
- `participantId`는 LiveKit SID가 아니라 `meeting_participant` 테이블의 PK 값(작은 정수)인지 확인

### 8) 정리

```powershell
$params = @{
    Uri     = "http://localhost:8080/api/meetings/$($meeting3.id)/end"
    Method  = "Post"
    Headers = @{ Authorization = "Bearer $token1" }
}
Invoke-RestMethod @params
```
LiveKit Cloud Sessions 탭에서 room이 `closed`로 바뀌는지 확인(기존 `/end` 시나리오와 동일).

---

## 시나리오: 참가자 역할 변경 (PATCH /participants/{participantId}/role)

`ConnectedMemberService`와 마찬가지로 자동화 테스트는 `RoomServiceClient`를 mock
처리하므로, **실제 LiveKit room에서 호스트 표시가 진짜로 넘어가는지는 이 문서로만
확인된다.**

공통 준비의 `$token1`(host, memberId=1), `$token2`(participant, memberId=2)를 그대로 쓴다.

### 1) 새 회의 생성 후 host/participant 둘 다 실제 접속

```powershell
$body = @{
    projectId            = <projectId>
    title                = "role transfer test"
    startAt              = "2026-07-23T10:00:00Z"
    participantMemberIds = @(2)
} | ConvertTo-Json -Depth 5

$params = @{
    Uri         = "http://localhost:8080/api/meetings"
    Method      = "Post"
    Headers     = @{ Authorization = "Bearer $token1" }
    ContentType = "application/json"
    Body        = $body
}
$meeting4 = Invoke-RestMethod @params
$meeting4
```
응답의 `participants` 배열에서 memberId=2 항목의 `participantId`를 적어둔다 — 이후 위임
호출의 경로 파라미터로 쓴다.

host(`$token1`), participant(`$token2`) 각각 `/join` 호출 후 "참가자 현황 조회" 시나리오
4~6번과 같은 방식으로 meet.livekit.io에 실제 접속시켜 둔다(마이크/카메라 상태는 이번
시나리오와 무관, 아무 값이나 괜찮음).

### 2) host가 접속 중인 participant에게 위임

```powershell
$body = @{ role = "HOST" } | ConvertTo-Json
$params = @{
    Uri         = "http://localhost:8080/api/meetings/$($meeting4.id)/participants/<위에서 적어둔 participantId>/role"
    Method      = "Patch"
    Headers     = @{ Authorization = "Bearer $token1" }
    ContentType = "application/json"
    Body        = $body
}
Invoke-RestMethod @params
```
**예상 결과**: `{ participantId: <해당 값>, role: "HOST" }`

### 3) 참가자 현황 조회로 실제로 역할이 뒤바뀌었는지 확인

```powershell
$params = @{
    Uri     = "http://localhost:8080/api/meetings/$($meeting4.id)/connected-members"
    Method  = "Get"
    Headers = @{ Authorization = "Bearer $token1" }
}
Invoke-RestMethod @params | ConvertTo-Json -Depth 5
```
**예상 결과**: `memberId=1`이 `role="PARTICIPANT"`, `memberId=2`가 `role="HOST"`로 뒤바뀌어 있다.

### 4) 강등된 쪽(memberId=1)이 `/join`으로 재접속하면 새 role의 토큰이 나오는지 확인

```powershell
$params = @{
    Uri     = "http://localhost:8080/api/meetings/$($meeting4.id)/join"
    Method  = "Post"
    Headers = @{ Authorization = "Bearer $token1" }
}
$rejoin1 = Invoke-RestMethod @params
$rejoin1.role
```
**예상 결과**: `role: "PARTICIPANT"` (재접속 전 DB에 이미 반영돼 있어야 함 — 응답 바디에
바로 `role` 필드가 있어 JWT를 굳이 디코드할 필요 없음)

### 5) 접속 안 한 사람을 대상으로 위임 시도 → 404 MEETING_007

`/join`을 한 번도 안 한 제3의 memberId(예: `member 3`을 프로젝트에 추가하고 회의 생성 시
초대만 해둔 뒤 `/join`은 호출하지 않은 상태)의 `participantId`로 위임을 시도한다.

```powershell
function Invoke-SafePatch($uri, $token, $body) {
    try {
        Invoke-RestMethod -Uri $uri -Method Patch -Headers @{ Authorization = "Bearer $token" } `
            -ContentType "application/json" -Body $body
    } catch {
        Write-Host "Status:" $_.Exception.Response.StatusCode.value__
        Write-Host "Body:" $_.ErrorDetails.Message
    }
}

$body = @{ role = "HOST" } | ConvertTo-Json
Invoke-SafePatch "http://localhost:8080/api/meetings/$($meeting4.id)/participants/<미접속자 participantId>/role" $token1 $body
```
**예상 결과**: `Status: 404`, `Body`의 `code`가 `MEETING_007`

### 6) (선택, 시간 되면) 동시 위임 방어 체감

두 브라우저 탭(또는 두 PowerShell 세션)에서 같은 host 토큰으로 서로 다른 대상에게 거의
동시에 위임 요청을 두 번 보내본다. 하나는 200, 다른 하나는 403(`AUTH_005`)이 나오면
정상 — 자동화된 동시 요청 재현은 아니라 참고용.

### 7) (선택, 낮은 우선순위) LiveKit attributes가 병합인지 통째 교체인지 확인

지금은 attributes에 `role` 키 하나만 쓰기 때문에 이 확인이 당장 급하진 않다. 여유가 있고
LiveKit CLI(`lk`)나 LiveKit REST API로 참가자 attributes를 직접 조작할 수 있는 사람이
있으면, 위임 전에 대상 participant에게 `role`이 아닌 임의의 attribute를 하나 심어두고
위임(2번) 이후에도 그 값이 남아있는지 확인해본다. 남아있으면 병합, 사라지면 통째 교체 —
어느 쪽이든 지금 코드를 고칠 필요는 없고, 확인 자체가 목적이다.

---

## 시나리오: 세션 대화기록 변환 (LiveKit·웹훅 없이)

**이 시나리오만 위의 공통 준비가 필요 없다.** 변환을 기동하는 것이 웹훅이 아니라
스케줄러이기 때문이다 — 스케줄러는 "파일이 준비됐는데 대기열에 없는 녹음" 을 매 분 훑으므로,
`session_recording` 에 `COMPLETED` 행을 손으로 넣으면 LiveKit 없이 전 구간이 돈다.
JWT 도, 회의 입장도 필요 없다.

확인되는 것: 서명 주소 발급 → `ai` 호출 → 발화 저장 → **절대 시각 환산**.
확인 안 되는 것: 실제 녹음·업로드·웹훅, 그리고 `objectKey` 의 실제 형태(배포 후 별도 확인).

명령은 bash/zsh 기준(macOS/Linux). **Docker Desktop for Mac 에서는 `--network host` 가
동작하지 않으므로**, 컨테이너에서 MinIO 를 부를 때는 호스트 포트가 아니라 compose 네트워크의
서비스 이름(`http://minio:9000`)을 쓴다. 아래 명령은 그렇게 되어 있다.

### 1) 저장소와 DB 띄우기

리포 루트에서:

```bash
docker compose up -d postgres minio minio-init
docker compose logs minio-init      # 버킷 생성 + 익명 차단이 끝났는지 확인
```

`minio-init` 은 MinIO 가 뜰 때까지 기다렸다가 버킷을 만들고 익명 접근을 끊은 뒤 종료된다.
`MinIO 를 기다린다` 만 반복되면 자격증명이 안 맞는 것이다.

콘솔은 `http://localhost:9001` (기본 계정 `secome` / `secome-secret`).

익명 읽기가 정말 막혔는지는 서명 없이 받아 보면 안다 — `AccessDenied` 가 나와야 정상이다.

```bash
curl -s http://localhost:9000/secome-recordings/meetings/1/sessions/1.ogg | head -c 200
```

### 2) 한국어 음성 파일 올리기

몇십 초짜리 한국어 음성이면 된다. 확장자는 반드시 `.ogg` — `ai` 서버가 확장자로 포맷을
판별한다. 없으면 `ffmpeg`(`brew install ffmpeg`)으로 만든다.

```bash
ffmpeg -i 아무거나.m4a -c:a libopus -b:a 32k sample.ogg
```

`docker compose run` 은 compose 네트워크에 붙으므로 macOS 에서도 그대로 된다.

```bash
docker compose run --rm --entrypoint sh \
  -v "$PWD/sample.ogg:/sample.ogg" minio-init -c \
  "mc alias set local http://minio:9000 secome secome-secret && \
   mc cp /sample.ogg local/secome-recordings/meetings/1/sessions/1.ogg"
```

`mc` 를 호스트에 깔았다면(`brew install minio/stable/mc`) 이쪽이 더 짧다.

```bash
mc alias set secome-local http://localhost:9000 secome secome-secret
mc cp sample.ogg secome-local/secome-recordings/meetings/1/sessions/1.ogg
```

### 3) 녹음 행 직접 넣기

`session_recording.session_id` 가 `meeting_session` 을 참조하고, 그게 다시
`meeting → project → member` 로 이어진다. 빈 DB 라면 사슬을 통째로 만든다.

**여러 번 실행해도 안전하게 써 뒀다.** 확인하다 보면 다시 돌릴 일이 생기는데, 그냥 INSERT 하면
프로젝트·회의가 중복으로 쌓이고 `session_recording` 의 `egress_id`·`session_id` 유니크에
걸린다.

```bash
docker exec -i secome-postgres psql -U secome -d secome <<'SQL'
INSERT INTO member (provider, oauth_id, email, name, created_at)
VALUES ('GOOGLE', 'stt-local', 'stt@local', '변환테스트', now())
ON CONFLICT (provider, oauth_id) DO NOTHING;

INSERT INTO project (project_name, description, created_by, created_at)
SELECT 'STT 로컬 확인', null, m.id, now() FROM member m WHERE m.oauth_id = 'stt-local'
  AND NOT EXISTS (SELECT 1 FROM project WHERE project_name = 'STT 로컬 확인');

INSERT INTO meeting (project_id, title, start_at, created_at)
SELECT p.id, '변환 확인용 회의', now(), now() FROM project p WHERE p.project_name = 'STT 로컬 확인'
  AND NOT EXISTS (SELECT 1 FROM meeting WHERE title = '변환 확인용 회의');

INSERT INTO meeting_session (meeting_id, topic, duration_minutes, status)
SELECT g.id, '변환 확인용 세션', 10, 'ENDED' FROM meeting g WHERE g.title = '변환 확인용 회의'
  AND NOT EXISTS (SELECT 1 FROM meeting_session WHERE topic = '변환 확인용 세션');

-- 여기가 핵심. started_at 이 발화 시각 환산의 기준점이 된다.
-- object_key 는 2번에서 올린 경로와 글자 그대로 같아야 한다 (session_id 와 무관하다).
INSERT INTO session_recording (session_id, egress_id, status, object_key, started_at, ended_at, created_at)
SELECT s.id, 'manual-stt-1', 'COMPLETED', 'meetings/1/sessions/1.ogg',
       TIMESTAMP '2026-07-30 01:00:00', TIMESTAMP '2026-07-30 01:10:00', now()
FROM meeting_session s WHERE s.topic = '변환 확인용 세션'
ON CONFLICT ON CONSTRAINT uk_session_recording_egress_id DO NOTHING;
SQL
```

### 4) `ai` 서버와 백엔드 띄우기

`ai` 서버는 **호스트에서** 띄운다. 컨테이너 안이면 서명 주소의 `localhost:9000` 이 MinIO 가
아니라 자기 자신을 가리켜 다운로드가 실패한다.

```bash
cd ai && source .venv/bin/activate && uvicorn main:app --reload --port 7777
```

`.env` 에 `GMS_KEY` 가 있어야 한다. 없으면 STT 호출이 5xx 로 떨어지고, 그건 재시도 대상이라
1분마다 계속 다시 시도한다.

새 터미널에서:

```bash
cd backend && ./gradlew bootRun
```

### 5) 기다렸다가 확인

스케줄러는 1분 주기다. 일감을 찾으면 그때만 로그를 남긴다.

```
세션 변환을 시작합니다. 새로 등록 1건, 처리 대상 1건
```

```bash
docker exec -i secome-postgres psql -U secome -d secome <<'SQL'
SELECT id, status, attempts, last_error FROM session_transcription;
SELECT spoken_at, ended_at, left(text, 40) FROM session_utterance ORDER BY spoken_at;
SQL
```

봐야 할 것 세 가지.

- `session_transcription.status` 가 `COMPLETED`
- `session_utterance` 의 `spoken_at` 이 증가한다
- **`spoken_at` 이 `01:00:00` + 오프셋과 맞는다.** 첫 발화가 오디오 3.2초 지점이면
  `01:00:03.200` 이어야 한다. 이게 어긋나면 환산 기준점이 틀린 것이다

### 6) 실패 경로도 본다

두 갈래가 실제로 다르게 도는지 확인한다. 이 구분이 이번 작업의 핵심 중 하나다.

녹음은 **세션당 하나**이고 `egress_id` 도 유니크라, 실패 케이스마다 세션을 새로 만들어야 한다.
아래는 "없는 파일" 케이스다.

```bash
docker exec -i secome-postgres psql -U secome -d secome <<'SQL'
INSERT INTO meeting_session (meeting_id, topic, duration_minutes, status)
SELECT g.id, '변환 실패 확인용 세션', 10, 'ENDED' FROM meeting g WHERE g.title = '변환 확인용 회의'
  AND NOT EXISTS (SELECT 1 FROM meeting_session WHERE topic = '변환 실패 확인용 세션');

INSERT INTO session_recording (session_id, egress_id, status, object_key, started_at, ended_at, created_at)
SELECT s.id, 'manual-stt-missing', 'COMPLETED', 'meetings/1/sessions/nope.ogg',
       TIMESTAMP '2026-07-30 01:00:00', TIMESTAMP '2026-07-30 01:10:00', now()
FROM meeting_session s WHERE s.topic = '변환 실패 확인용 세션'
ON CONFLICT ON CONSTRAINT uk_session_recording_egress_id DO NOTHING;
SQL
```

**다시 하면 될 수도 있는 실패(5xx) → 재시도한다.** 위 케이스다. `ai` 가 파일을 못 받아 502 를
주고, `attempts` 가 1분마다 늘다가 5에서 `FAILED` 로 확정돼야 한다. 확정 전까지는 `PENDING`
과 `RUNNING` 을 오간다.

**다시 해도 같은 실패(4xx) → 재시도하지 않는다.** 25MB 를 넘는 파일을 올리고 같은 방식으로
세션·녹음을 하나 더 만든다. `status` 가 `FAILED`, `attempts` 가 **1에서 멈춰야** 한다.
1을 넘어간다면 4xx 를 재시도 대상으로 잘못 분류한 것이다.

```bash
# 25MB 초과 더미 (내용은 아무래도 좋다 — 크기 검사가 먼저 걸린다)
mkfile 30m big.ogg 2>/dev/null || head -c 30000000 /dev/urandom > big.ogg
```

```bash
docker exec -i secome-postgres psql -U secome -d secome -c \
  "SELECT status, attempts, left(last_error, 60) FROM session_transcription ORDER BY id;"
```

**버려진 선점 회수**도 여기서 볼 수 있다. 변환 중에 백엔드를 강제 종료하면 행이 `RUNNING`
으로 남는데, 15분 뒤 다음 주기가 되찾아 `attempts` 를 하나 더 올린다. 급하면
`SessionTranscriptionQueue.ABANDONED_AFTER` 를 잠깐 줄여서 본다.

### 7) 정리

```bash
docker exec -i secome-postgres psql -U secome -d secome <<'SQL'
DELETE FROM session_utterance;
DELETE FROM session_transcription;
DELETE FROM session_recording WHERE egress_id LIKE 'manual-stt-%';
SQL
```

---

## Swagger UI로 테스트하기

PowerShell 명령어 대신 브라우저에서 클릭으로 테스트하고 싶다면, 이 프로젝트엔 Swagger UI가
이미 설정돼 있다 (`OpenApiConfig.java`, `bearerAuth` 스킴). **위 시나리오의 HTTP 호출은 전부
대체 가능** — 단 **DB에 직접 값을 넣어야 하는 단계(예: member 프로젝트 추가)는 Swagger로는
안 되고 그건 여전히 psql로 해야 한다.**

1. 백엔드가 떠 있는 상태에서 브라우저로 접속: `http://localhost:8080/api/swagger-ui/index.html`
   (context-path가 `/api`라 앞에 붙음)
2. 우측 상단 **Authorize** 버튼 클릭 → `TokenMintTest`로 뽑은 토큰 값만 붙여넣기
   (`Bearer ` 접두어는 UI가 알아서 붙이므로 순수 토큰 문자열만 입력)
3. 테스트할 API를 펼치고 **Try it out** → 요청 바디/경로 파라미터 채우고 **Execute**
   (`POST /api/projects`, `POST /api/meetings`, `POST /api/meetings/{meetingId}/join`,
   `POST /api/meetings/{meetingId}/end` 등 — 어느 시나리오든 필요한 API를 그때그때 호출)
4. member2로 테스트할 땐 Authorize에서 토큰을 member2 것으로 바꿔서 다시 Authorize 해야
   한다 — Swagger UI는 한 번에 토큰 하나만 유지된다.
5. 응답 코드/바디는 화면에 그대로 표시되고, LiveKit Cloud 대시보드 확인이나 DB 확인(`psql`)은
   위 단계와 동일하게 별도로 진행.

## 문제 생기면

**회의/프로젝트 생성 시 500 에러** → 십중팔구 로컬 DB 스키마 드리프트. `docker exec -it
secome-postgres psql -U secome -d secome -c "\d meeting"` 로 실제 컬럼을 까보고,
지금 엔티티(`Meeting.java`)와 안 맞으면(`project_id` 없음, `team_id`/`end_at`가 남아있음 등)
`ddl-auto`를 잠깐 `create`로 바꿔서 재기동하거나 `docker compose down -v` 로 볼륨을 밀고
새로 시작. (로컬 DB 볼륨이 팀→프로젝트 리팩터링 이전의 오래된 스키마를 그대로 갖고 있어서
생기는 문제 — `ddl-auto: update`는 없는 컬럼을 추가는 해도 안 쓰는 컬럼은 지우지 않고,
기존 행이 있는 테이블에 `NOT NULL` 컬럼 추가는 실패할 수 있다.)

**PowerShell에서 여러 줄 명령이 중간에 끊겨 실행됨** → 백틱(`` ` ``) 줄바꿈은 붙여넣기 중에
깨지기 쉽다. 파라미터는 위 예시처럼 해시테이블로 묶어서(`splatting`) `Invoke-RestMethod @params`
형태로 쓰면 안전하다.

**토큰 만료** → `TokenMintTest`가 발급하는 토큰은 30분 유효. 지나면 공통 준비 4번부터 다시.
