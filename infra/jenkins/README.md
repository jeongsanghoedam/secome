# Jenkins (CI/CD 서버)

SSAFY 서버(`i15e105.p.ssafy.io`)에서 Docker 컨테이너로 동작한다.
Caddy 가 `/jenkins` 서브패스로 리버스 프록시한다.

## 왜 커스텀 이미지인가

공식 `jenkins/jenkins` 이미지에는 docker CLI 가 없다.
CD 스테이지에서 호스트의 Docker 를 다뤄야 하므로 CLI 를 얹은 이미지를 쓴다.

`FROM` 태그를 `lts` 가 아니라 정확한 버전으로 박아 둔 이유는, 이미지를 다시
빌드할 때 Jenkins 본체가 조용히 올라가서 플러그인 호환성이 깨지는 걸 막기 위함이다.
업그레이드는 의도적으로 태그를 올려서 한다.

## 빌드

```bash
docker build -t jenkins-with-docker:2.568.1 .
```

## 실행

```bash
docker run -d --name jenkins \
  --restart unless-stopped \
  -p 127.0.0.1:8080:8080 \
  -p 50000:50000 \
  -v /home/ubuntu/jenkins-data:/var/jenkins_home \
  -v /var/run/docker.sock:/var/run/docker.sock \
  --group-add 988 \
  -e JENKINS_OPTS=--prefix=/jenkins \
  jenkins-with-docker:2.568.1
```

| 옵션 | 이유 |
|---|---|
| `-p 127.0.0.1:8080:8080` | 외부에 직접 노출하지 않는다. Caddy 를 통해서만 접근. |
| `-v .../jenkins-data:/var/jenkins_home` | job·플러그인·크리덴셜이 여기 남는다. 컨테이너를 갈아끼워도 보존된다. |
| `-v /var/run/docker.sock:...` | CD 스테이지에서 docker 명령을 쓰기 위함. 아래 "보안" 참고. |
| `--group-add 988` | 호스트 docker 그룹 GID. 없으면 소켓 권한 거부가 난다. |
| `-e JENKINS_OPTS=--prefix=/jenkins` | Caddy 서브패스와 맞춘다. 빠지면 webhook 이 CSRF 에 걸린다. |

`988` 은 이 호스트의 값이다. 서버를 새로 만들면 `getent group docker` 로 확인해서 바꾼다.

## Caddy

```caddyfile
i15e105.p.ssafy.io {
	encode gzip
	redir / /jenkins/
	reverse_proxy /jenkins* 127.0.0.1:8080
}
```

`reverse_proxy /jenkins*` 는 prefix 를 떼지 않고 그대로 넘긴다.
`handle_path` 로 바꾸면 prefix 가 잘려서 Jenkins 쪽 `--prefix` 설정과 어긋난다.

## GitHub 연동

- Webhook Payload URL: `https://i15e105.p.ssafy.io/jenkins/github-webhook/`
  - **끝 슬래시 필수.** 없으면 302 가 나고 GitHub 은 리다이렉트를 따라가지 않는다.
  - `/jenkins` 를 빼면 Caddy 에 매칭되는 핸들러가 없어 200 빈 응답이 온다.
    GitHub 쪽은 성공으로 보이는데 빌드는 돌지 않는 상태가 되니 주의.
- Jenkins URL (`Manage Jenkins → System`): `https://i15e105.p.ssafy.io/jenkins/`

## 보안

`docker.sock` 을 마운트했으므로 파이프라인은 호스트에 대해 사실상 root 권한을 가진다.
그래서 다음 두 가지를 반드시 지킨다.

- 배포 스테이지에는 `when { branch 'main' }` 을 건다.
  임의 브랜치의 Jenkinsfile 이 실행되면 그게 곧 호스트 장악이다.
- Jenkins 익명 접근을 열지 않는다.

## 크리덴셜

| ID | 종류 | 용도 |
|---|---|---|
| `github-pat` | Username with password | 레포 clone, 빌드 상태 보고 |
| `secome-prod-env` | Secret file | 운영 `.env` (DB·OAuth·JWT) |
