# 런타임 전용 이미지. jar 빌드는 이 안에서 하지 않는다.
# Jenkins 가 이미 assemble 로 jar 를 만들어 두었고, Gradle 캐시도 거기 살아 있어서
# 여기서 다시 빌드하면 의존성을 매번 새로 받게 된다.
FROM eclipse-temurin:21-jre

# 컨테이너 헬스체크용. 이게 없으면 배포 성공 여부를 컨테이너 밖에서 판단해야 하는데,
# 앱 포트를 127.0.0.1 로만 열어 둬서 Jenkins 컨테이너에서 직접 찌를 수가 없다.
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/*

WORKDIR /app

# 버전이 올라가도 그대로 동작하도록 와일드카드로 받는다.
COPY build/libs/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
