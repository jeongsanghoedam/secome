# Jenkins 컨테이너에는 Node/pnpm 이 없다. 그래서 백엔드(Dockerfile 이 jar 만 담는 것)와 달리
# 여기서는 빌드까지 이미지 안에서 한다.
FROM node:22-alpine

WORKDIR /app

RUN corepack enable

# 의존성 레이어를 소스 레이어보다 먼저 캐싱한다 — package.json 만 바뀌지 않으면
# pnpm install 을 다시 하지 않는다.
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
RUN pnpm install --frozen-lockfile

COPY . .

# 배포 경로(/dev 등)를 빌드 시점에 고정한다 — Next 의 basePath 는 런타임에 못 바꾼다.
ARG NEXT_PUBLIC_BASE_PATH=
ENV NEXT_PUBLIC_BASE_PATH=$NEXT_PUBLIC_BASE_PATH
RUN pnpm run build

EXPOSE 3000

CMD ["pnpm", "start"]
