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
