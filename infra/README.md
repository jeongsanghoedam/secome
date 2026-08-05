# secome 인프라 구성

한 대의 EC2 위에 Caddy(호스트) + Docker 컨테이너들이 올라가 있다.
외부에 열린 포트는 80/443/22 뿐이고, 모든 HTTP 트래픽은 Caddy 가 경로로 갈라 준다.

Jenkins 컨테이너 자체의 운영(빌드·실행 옵션)은 [`jenkins/README.md`](./jenkins/README.md) 참고.

## 전체 그림

```mermaid
graph TB
    subgraph 외부
        U[사용자 / 브라우저]
        GH[GitHub]
        GO[Google OAuth]
    end

    subgraph EC2["EC2 · i15e105.p.ssafy.io"]
        C[Caddy · :80 :443<br/>systemd]

        subgraph D[Docker]
            J[jenkins<br/>:8080 in container]
            A[secome-api<br/>:8080 in container]
            AI[secome-ai<br/>:7777, 호스트 노출 없음]
            M[secome-postgres<br/>:5432, 호스트 노출 없음]
        end
    end

    U -->|https /api/*| C
    U -->|https /jenkins/*| C
    GH -->|webhook POST| C
    C -->|127.0.0.1:8080| J
    C -->|127.0.0.1:8081| A
    A -->|compose 네트워크 postgres:5432| M
    A -->|compose 네트워크 ai:7777| AI
    AI -->|compose 네트워크 postgres:5432| M
    J -->|docker.sock| D
    A -.->|OAuth| GO
    AI -.->|LLM·임베딩| GMS[GMS API]
```

### secome-ai 를 Caddy 에 붙이지 않는 이유

AI 서버(FastAPI)에는 **인증이 없다.** 요청자를 식별하는 `memberId` 를 요청 본문으로 받아 그대로 신뢰하기 때문에, 외부에 노출되면 누구나 임의의 `memberId` 를 보내 남의 프로젝트 문서·회의록을 조회할 수 있다.

그래서 `docker-compose.prod.yml` 의 `ai` 서비스는 `ports` 를 열지 않고, compose 네트워크 안에서 `secome-api` 만 `http://ai:7777` 로 접근한다. Caddy 라우팅 대상도 아니다.

디버깅이 필요하면 호스트에서 컨테이너 안으로 들어가 확인한다.

```bash
docker logs -f secome-ai
docker exec secome-ai curl -fsS http://localhost:7777/health
```

### AI 엔드포인트가 `/ai/*` 인 이유

AI 서버의 엔드포인트 주소는 `/api/ai/*` 가 아니라 **`/ai/*`** 다. 아래 경로 매핑 표를 보면 Caddy 의
`reverse_proxy /api*` 가 `/api` 로 시작하는 모든 요청을 Spring Boot(`:8081`)로 보낸다. 만약 AI 주소가
`/api/ai/*` 였다면, 나중에 AI 서버를 Caddy 에 붙일 일이 생겼을 때 이 규칙에 먹혀 Spring 으로 넘어가
404 가 된다. `/ai/*` 는 `/api*` 패턴에 걸리지 않는다.

지금은 AI 서버가 Caddy 뒤에 없으므로 이 충돌이 실제로 발생하지는 않는다. 앞으로 노출하게 되더라도
경로 때문에 막히지 않게 미리 피해 둔 것이다.

AI 서버는 백엔드와 **같은 PostgreSQL** 을 쓴다. 백엔드 테이블은 읽기만 하고, 임베딩 저장용 `document_embeddings` 테이블과 `pgvector` 확장은 AI 서버가 기동할 때 자동 생성한다. 이 때문에 운영 postgres 이미지가 `postgres:17` 에서 **`pgvector/pgvector:pg17`** 로 바뀌었다(같은 PG17 이라 볼륨 호환). 자세한 동작은 [`ai/docs/API.md`](../ai/docs/API.md) 참고.

## 도메인 · 경로 매핑

도메인은 SSAFY 가 발급한 **`i15e105.p.ssafy.io`** 하나뿐이다.
서브도메인을 못 쓰므로 경로(prefix)로 서비스를 가른다. TLS 인증서는 Caddy 가 자동 발급·갱신한다.

| 경로 | 프록시 대상 | 실제 서비스 | prefix 처리 |
|---|---|---|---|
| `/jenkins*` | `127.0.0.1:8080` | Jenkins | **떼지 않음** |
| `/api*` | `127.0.0.1:8081` | Spring Boot (prod) | **떼지 않음** |
| `/dev/api*` | `127.0.0.1:13000` | Spring Boot (dev) | `/dev` 만 뗀다 |
| `/dev*` | `127.0.0.1:18080` | Next.js (dev) | **떼지 않음** |
| `/rec-dev`, `/rec-dev/*` | `127.0.0.1:19000` | MinIO (dev 녹음) | **떼지 않음** |
| `/rec`, `/rec/*` | `127.0.0.1:9000` | MinIO (prod 녹음) | **떼지 않음** |
| `/upload-dev`, `/upload-dev/*` | `127.0.0.1:19000` | MinIO (dev 업로드 파일) | **떼지 않음** |
| `/upload`, `/upload/*` | `127.0.0.1:9000` | MinIO (prod 업로드 파일) | **떼지 않음** |
| 나머지 (`/` 포함) | `127.0.0.1:3000` | Next.js (prod) | — |

dev 백엔드는 프론트엔드(Next.js)의 rewrites 를 거치지 않고 Caddy 에서 바로 간다. `/dev` 만
떼고 `/api` 는 살려서 넘기므로 dev 전용 프로파일 없이 prod 와 같은 context-path 를 쓴다.

```caddyfile
@devApi path /dev/api*
handle @devApi {
    uri strip_prefix /dev
    # 이 헤더가 없으면 OAuth 콜백 URL 이 /dev 없이 만들어진다
    # (forward-headers-strategy: framework 가 이걸 읽는다).
    reverse_proxy 127.0.0.1:13000 {
        header_up X-Forwarded-Prefix /dev/api
    }
}

# 녹음 저장소. 경로가 버킷 이름과 같아야 한다 — 이유는 아래.
#
# `reverse_proxy /rec* ...` 로 쓰면 안 된다. /rec 는 /rec-dev 의 prefix 라서 dev 요청까지
# 삼키고, 그때 dev 녹음이 prod MinIO 로 간다. Caddy 가 더 긴 prefix 를 우선하긴 하지만
# 그 정렬에 기대지 않는다. 버킷 이름 뒤에는 `/` 나 문자열 끝만 오므로 이렇게 가른다.
@recDev path /rec-dev /rec-dev/*
handle @recDev {
    reverse_proxy 127.0.0.1:19000
}

@recProd path /rec /rec/*
handle @recProd {
    reverse_proxy 127.0.0.1:9000
}
```

### 라우트가 없으면 404 가 나고, 그 404 는 MinIO 가 낸 것이 아니다

`@recProd` 를 빠뜨린 채 prod 를 돌린 적이 있다. MinIO 도 버킷도 크리덴셜도 다 준비돼 있었지만
Caddy 에 `/rec` 라우트가 없어서 요청이 catch-all 로 흘러 **prod 프론트엔드(Next.js)** 에 닿았고,
Next.js 가 모르는 경로라 404 를 돌려줬다. LiveKit 로그에는 이렇게 찍힌다.

```
S3 upload failed: ... StatusCode: 404, RequestID: , HostID: , api error NotFound: Not Found
```

**`RequestID` 와 `HostID` 가 비어 있으면 MinIO 는 그 요청을 본 적도 없다.** MinIO 가 낸 응답에는
`x-amz-request-id` 가 반드시 붙는다. 권한 문제라면 404 가 아니라 403 `AccessDenied` 다.

라우트가 살아 있는지는 아래로 확인한다. `server: MinIO` 헤더가 붙은 403 이 정상이다 —
버킷 목록 조회를 익명으로 막아 둔 결과라 라우팅은 맞다는 뜻이다.

```bash
curl -sI https://i15e105.p.ssafy.io/rec | grep -iE '^(HTTP|server)'
```

### 녹음 저장소는 경로가 곧 버킷 이름이다

`/minio*` 같은 별도 prefix 를 붙일 수 없다. presigned URL 의 서명 대상에 **host 와 경로가
함께** 들어가기 때문이다.

`RECORDING_S3_ENDPOINT=https://i15e105.p.ssafy.io` 로 서명하면 SDK 가 만드는 주소는
`https://i15e105.p.ssafy.io/<버킷>/<키>` 이고, MinIO 는 **자기가 받은 경로**로 서명을 검증한다.
그래서 Caddy 가 경로를 손대면 안 된다 — prefix 를 붙여도, `handle_path` 로 떼어내도 서명이
어긋나 403 이 난다. 버킷 이름을 그대로 라우팅 prefix 로 쓰면 양쪽이 저절로 맞는다.

같은 이유로 **경로를 버킷 이름과 다르게 예쁘게 만들 수도 없다.** `/audio/*` 를 받아
`/rec-dev/*` 로 rewrite 하면, 서명은 요청한 쪽이 `/audio/...` 로 계산했는데 MinIO 는
`/rec-dev/...` 를 받아 다시 계산하므로 403 이다. 공개 경로를 바꾸고 싶으면 방법은 하나뿐이다 —
버킷 이름 자체를 바꾼다.

**그래서 dev 와 prod 의 `RECORDING_S3_BUCKET` 이 서로 달라야 한다.** 같으면 Caddy 규칙 하나가
두 스택을 가리키게 되어 한쪽만 동작한다. 운영은 `rec`, dev 는 `rec-dev` 다.

업로드(LiveKit Cloud → MinIO)도 같은 주소를 쓴다. 그쪽은 서명을 LiveKit 이 직접 만들지만
경로 규칙은 동일하다. **업로드는 웹훅과 무관하다** — LiveKit 이 MinIO 에 직접 올리고,
웹훅은 "끝났다"는 통보만 따로 온다. 그래서 이 라우트가 없으면 웹훅과 상관없이 업로드가 실패한다.

### 업로드 파일 저장소 라우트

```caddyfile
# 사용자가 올린 파일. 녹음과 같은 MinIO 지만 버킷이 다르다.
#
# @recDev 와 같은 이유로 `reverse_proxy /upload* ...` 로 쓰면 안 된다. /upload 는
# /upload-dev 의 prefix 라서 dev 요청까지 삼키고, 그때 dev 파일이 prod MinIO 로 간다.
@uploadDev path /upload-dev /upload-dev/*
handle @uploadDev {
    reverse_proxy 127.0.0.1:19000
}

@uploadProd path /upload /upload/*
handle @uploadProd {
    reverse_proxy 127.0.0.1:9000
}
```

prefix 를 떼지 않는 이유는 녹음과 다르다. 이쪽 주소는 **서명하지 않으므로** 경로를 손대도
403 이 나지 않는다. 그래도 떼면 안 되는 건 MinIO 가 path-style 이라서다 — `/<버킷>/<키>` 를
그대로 받아야 버킷을 찾는다. `handle_path` 로 `/upload` 를 자르면 버킷 없는 요청이 되어 404 다.

서명이 없으니 원한다면 dev 를 `/dev/upload/*` 로 두고 `uri strip_prefix /dev` 를 걸어 dev·prod
버킷 이름을 둘 다 `upload` 로 통일할 수도 있다. 그렇게 하지 않은 이유는 녹음(`rec`/`rec-dev`)과
방식을 하나로 두는 편이 판단할 것이 적기 때문이다.

**버킷 이름을 `upload` 로 고른 이유.** 내용이 아니라 출처를 말하는 이름이라, 허용 파일 타입이
늘거나 줄어도 계속 맞는다. `/img` 는 프론트엔드가 `public/img/` 로 쓰고 싶어할 경로여서
피했다 — 나중에 누가 그 폴더를 만들면 요청이 catch-all 대신 이 라우트에 걸려 404 가 되고,
증상이 "이미지 하나가 안 뜬다"라서 Caddy 를 의심하기까지 오래 걸린다.

### prefix 를 떼지 않는 이유

Caddy 의 `reverse_proxy /api*` 는 경로를 그대로 넘긴다. 받는 쪽이 자기 prefix 를 알고 있기 때문이다.

- Spring: `server.servlet.context-path: /api` (`application.yml`)
- Jenkins: `JENKINS_OPTS=--prefix=/jenkins` (컨테이너 실행 옵션)

`handle_path` 로 바꾸면 Caddy 가 prefix 를 잘라 버려서 양쪽 다 깨진다.
과거에 이 불일치로 GitHub webhook 이 403(`No valid crumb`)을 맞은 적이 있다.

특히 OAuth 콜백(`/api/login/oauth2/code/google`)은 Spring Security 가 앱 루트 기준으로 고정 생성하므로,
앱이 context-path 를 아는 방식이어야 경로가 어긋나지 않는다.

### `/` 는 프론트엔드가 받는다

Jenkins 만 있던 시절의 `redir / /jenkins/` 는 제거됐다. 지금은 위 라우트 어디에도 안 걸리는
요청 전부가 catch-all 로 prod 프론트엔드(`127.0.0.1:3000`)에 간다.

```caddyfile
reverse_proxy 127.0.0.1:3000
```

Next.js 는 자기가 SSR·라우팅을 하므로 정적 파일 서버(`file_server` + `try_files`)가 아니다.

## 포트

| 포트 | 바인딩 | 용도 | 외부 노출 |
|---|---|---|---|
| 80, 443 | `*` | Caddy (HTTP/HTTPS) | ✅ 의도됨 |
| 22 | `0.0.0.0` | SSH | ✅ 의도됨 |
| 8080 | `127.0.0.1` | Jenkins | ❌ Caddy 경유만 |
| 8081 | `127.0.0.1` | Spring Boot | ❌ Caddy 경유만 |
| 9000 | `127.0.0.1` | MinIO S3 API (prod) | ❌ Caddy 경유만 |
| 9001 | `127.0.0.1` | MinIO 콘솔 (prod) | ❌ SSH 터널만 |
| 19000, 19001 | `127.0.0.1` | MinIO (dev) | ❌ 위와 같음 |
| 5432 | 없음 | PostgreSQL | ❌ compose 네트워크 전용 |
| 50000 | `0.0.0.0` | Jenkins 에이전트(JNLP) | ⚠️ **불필요하게 열림** — 아래 참고 |
| 2019 | `127.0.0.1` | Caddy admin API | ❌ |
| 29418, 8988, 8989 | `*` | 이 인스턴스에 원래 있던 프로세스(java/httpd). secome 과 무관 | ⚠️ 미확인 |

### 앱이 8081 인 이유

8080 은 Jenkins 가 이미 쓰고 있다. 같은 포트를 쓰면 컨테이너가 기동에 실패한다.
컨테이너 **내부**는 양쪽 다 8080 이고, 호스트 쪽만 8081 로 뺐다.

### 50000 은 닫아야 한다

Jenkins 에이전트용 포트인데, 지금은 별도 에이전트 없이 컨트롤러에서 직접 빌드하므로 쓰이지 않는다.
원래 컨테이너에는 이 바인딩이 없었고, 컨테이너를 재생성하는 과정에서 잘못 추가됐다.
다음 재생성 때 `-p 50000:50000` 을 빼면 된다.

## 컨테이너

| 이름 | 이미지 | 포트(호스트:컨테이너) | 영속 데이터 |
|---|---|---|---|
| `jenkins` | `jenkins-with-docker:2.568.1` (자체 빌드) | `127.0.0.1:8080:8080` | bind: `/home/ubuntu/jenkins-data` |
| `secome-api` | `secome-api:latest` (`backend/Dockerfile`) | `127.0.0.1:8081:8080` | 없음 (무상태) |
| `secome-postgres` | `pgvector/pgvector:pg17` | 없음 | volume: `postgres-data` |
| `secome-minio` | `minio/minio` | `127.0.0.1:9000:9000`, `127.0.0.1:9001:9001` | volume: `minio-data` |
| `secome-minio-init` | `minio/mc` | 없음 (일회성) | 없음 |

`secome-minio-init` 은 뜨자마자 버킷을 만들고 **익명 접근을 끊은 뒤 종료**한다. 인터넷에
열리는 저장소라 기본값에 기대면 안 된다 — 익명 읽기가 열려 있으면 객체 키만 알면 누구나
회의 녹음을 내려받는다. 두 명령 모두 여러 번 실행해도 결과가 같아서 배포마다 다시 돌아도 된다.

`secome-api` 와 `secome-postgres` 는 `docker-compose.prod.yml` 로 함께 뜨며,
compose 프로젝트 이름은 `secome` 이다. 앱은 DB 를 서비스 이름 `postgres` 로 찾는다.

Jenkins 컨테이너에는 `/var/run/docker.sock` 이 마운트돼 있다. 배포에 필요하지만,
파이프라인이 호스트에 대해 사실상 root 권한을 갖는다는 뜻이기도 하다.
그래서 배포 스테이지에 `when { branch 'main' }` 이 걸려 있다.

## CI/CD 흐름

```mermaid
sequenceDiagram
    participant Dev as 개발자
    participant GH as GitHub
    participant J as Jenkins
    participant D as Docker(호스트)

    Dev->>GH: git push
    GH->>J: webhook POST /jenkins/github-webhook/
    J->>GH: 레포 clone (github-pat)
    J->>J: Build (gradlew assemble)
    J->>J: Test (gradlew test, H2)
    alt 브랜치가 main
        J->>J: 크리덴셜 secome-prod-env → workspace/.env
        J->>D: docker compose -p secome up -d --build
        D->>D: postgres 기동 → healthy 대기 → app 기동
        J->>D: health 상태 polling (최대 150초)
        J->>J: .env 삭제
    else 그 외 브랜치
        J-->>J: Deploy 스킵 (when 조건)
    end
    J->>GH: 빌드 상태 보고
```

파이프라인 정의는 레포 루트의 `Jenkinsfile` 이다. Jenkins 는 빌드마다 GitHub 에서 새로 clone 해
그 안의 Jenkinsfile 을 읽는다 — 서버에 따로 올려 두는 파일이 아니다.

Multibranch Pipeline 이라 Jenkinsfile 이 있는 브랜치만 빌드 대상이 된다.

## 환경변수가 흐르는 경로

```
Jenkins 크리덴셜 (secome-prod-env, Secret file)
  └─ 배포 시 workspace/.env 로 복사 (withCredentials 블록 안에서만)
      └─ docker-compose.prod.yml 의 env_file: .env
          └─ 컨테이너 환경변수
              └─ application-prod.yml 의 ${DB_PASSWORD} 등으로 주입
```

- `application-prod.yml` 은 기본값을 주지 않는다. 값이 비면 **부팅이 실패**한다 — 설정이 빠진 채로 뜨는 사고를 막기 위함이다.
- `docker-compose.prod.yml` 도 `${DB_PASSWORD:?}` 가드를 걸어 둬서, 값이 없으면 compose 단계에서 먼저 멈춘다.
- `DB_HOST`/`DB_PORT`/`SPRING_PROFILES_ACTIVE` 는 compose 의 `environment:` 가 덮어쓴다.
  크리덴셜 `.env` 에 `DB_HOST=localhost` 가 남아 있어도 컨테이너에서는 `postgres` 가 된다.
- 배포가 끝나면 workspace 의 `.env` 는 삭제되고, `cleanWs()` 로 workspace 자체도 비워진다.

로컬 개발은 같은 메커니즘을 쓴다. 루트의 `.env` 를 `spring.config.import` 로 읽으며,
`application-local.yml` 에 기본값이 다 있어서 `.env` 없이도 부팅된다.

### 필요한 키

`.env.example` 이 원본이다. 운영 크리덴셜(`secome-prod-env`)과 dev 크리덴셜(`secome-dev-env`)에
아래가 모두 채워져 있어야 한다.

```
DB_NAME  DB_USERNAME  DB_PASSWORD
GOOGLE_CLIENT_ID  GOOGLE_CLIENT_SECRET
JWT_SECRET
CORS_ALLOWED_ORIGINS
FRONTEND_REDIRECT_URL  FRONTEND_FAILURE_URL
LIVEKIT_URL  LIVEKIT_API_KEY  LIVEKIT_API_SECRET
RECORDING_S3_ENDPOINT  RECORDING_S3_BUCKET  RECORDING_S3_ACCESS_KEY  RECORDING_S3_SECRET_KEY
GMS_KEY
```

`RECORDING_S3_*` 는 dev·prod 가 서로 달라야 한다 (`ENDPOINT` 는 같은 공개 도메인,
`BUCKET` 은 `rec-dev` / `rec`). 이유는 위 "녹음 저장소는 경로가 곧 버킷 이름이다" 참고.

## 외부 서비스에 등록해야 하는 값

| 대상 | 값 |
|---|---|
| GitHub webhook Payload URL | `https://i15e105.p.ssafy.io/jenkins/github-webhook/` (끝 슬래시 필수) |
| Jenkins URL 설정 | `https://i15e105.p.ssafy.io/jenkins/` |
| Google 승인된 리디렉션 URI (운영) | `https://i15e105.p.ssafy.io/api/login/oauth2/code/google` |
| Google 승인된 리디렉션 URI (dev) | `https://i15e105.p.ssafy.io/dev/api/login/oauth2/code/google` |
| Google 승인된 리디렉션 URI (로컬) | `http://localhost:8080/api/login/oauth2/code/google` |
| LiveKit Cloud webhook URL (운영) | `https://i15e105.p.ssafy.io/api/webhooks/livekit` |
| LiveKit Cloud webhook URL (dev) | `https://i15e105.p.ssafy.io/dev/api/webhooks/livekit` |

LiveKit 은 **프로젝트마다** 웹훅 URL 을 설정한다. dev 와 prod 가 같은 프로젝트를 쓰면
egress 완료 소식이 양쪽에 다 가고, 더 나쁜 건 룸 이름이 `meetingId` 라서
(`MeetingJoinService`) DB 가 분리된 dev·prod 의 같은 번호 회의가 **같은 룸**에 들어간다.
그래서 프로젝트를 dev 용으로 따로 만든다.

## 배포 성공 판정

`docker compose up -d` 는 컨테이너가 뜨기만 하면 성공으로 본다.
환경변수 하나가 비어 앱이 부팅에 실패해도 마찬가지다.

그래서 컨테이너에 healthcheck 를 걸고(`/api/actuator/health`),
Jenkins 는 `docker inspect` 로 그 상태가 `healthy` 가 될 때까지 기다린다(최대 150초).

`/actuator/health` 는 `SecurityConfig` 에서 `permitAll` 이다. 인증을 걸면 헬스체크가 401 을 받아
앱이 정상인데도 배포가 실패로 판정된다. 상세 정보는 `application-prod.yml` 의 `show-details: never` 로 감춘다.

## 아직 정리되지 않은 것

- 50000 포트 바인딩 제거
- 29418 / 8988 / 8989 에서 도는 프로세스의 정체 확인
- **업로드 파일 저장소의 버킷 이름이 Caddy 라우트와 어긋나 있다.** 크리덴셜의
  `FILE_S3_BUCKET` 이 prod `files` / dev `files-dev` 인데, Caddy 에 열린 prefix 는
  `/upload` / `/upload-dev` 다. `MinioFileStorage.publicUrl()` 이 만드는 주소
  (`<endpoint>/<버킷>/<키>`)가 라우트에 안 걸려 catch-all 로 새고, 업로드도 같은 공개
  endpoint 를 지나므로 **저장 자체가 실패한다** (dev·prod 둘 다).
  크리덴셜의 `FILE_S3_BUCKET` 을 `upload` / `upload-dev` 로 고치는 쪽으로 맞춘다 —
  두 버킷 모두 비어 있어 옮길 데이터가 없고, `.env.example` 과 `docker-compose*.yml` 기본값이
  이미 `upload` 다. 반대로 Caddy 를 `/files` 로 바꾸면 그 세 곳이 전부 어긋난다.
- LiveKit dev 프로젝트 분리 (지금 dev·prod 가 같은 프로젝트를 쓴다. 위 "외부 서비스에
  등록해야 하는 값" 참고)
