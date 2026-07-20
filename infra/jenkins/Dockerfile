# Jenkins 컨트롤러에 docker CLI 를 얹은 이미지.
# CD 스테이지에서 호스트의 docker.sock 을 통해 컨테이너를 다루기 위함이다.
# 태그를 lts 가 아니라 정확한 버전으로 박는다 — 이미지를 다시 빌드할 때
# Jenkins 본체가 조용히 업그레이드되면 플러그인 호환성이 깨질 수 있다.
FROM jenkins/jenkins:2.568.1

USER root

RUN apt-get update \
 && apt-get install -y --no-install-recommends ca-certificates curl gnupg \
 && install -m 0755 -d /etc/apt/keyrings \
 && curl -fsSL https://download.docker.com/linux/debian/gpg -o /etc/apt/keyrings/docker.asc \
 && chmod a+r /etc/apt/keyrings/docker.asc \
 && echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/debian $(. /etc/os-release && echo $VERSION_CODENAME) stable" > /etc/apt/sources.list.d/docker.list \
 && apt-get update \
 && apt-get install -y --no-install-recommends docker-ce-cli docker-compose-plugin docker-buildx-plugin \
 && rm -rf /var/lib/apt/lists/*

# buildx 가 없으면 docker build 가 legacy builder 로 폴백된다. legacy builder는
# 레이어 커밋이 느려서(특히 node_modules 처럼 파일 수가 많은 레이어), 프론트엔드
# 이미지 빌드에서 수십 초가 그냥 날아간다.

# 빌드/배포는 jenkins 유저로 돈다. docker.sock 접근 권한은 컨테이너 실행 시
# --group-add 로 호스트의 docker 그룹 GID 를 넣어서 해결한다.
USER jenkins
