// secome CI/CD 파이프라인.
// 빌드·테스트(백엔드)·프론트엔드 이미지 빌드는 모든 브랜치에서 돈다.
// 배포는 main 은 prod 스택, develop 은 dev 스택(/dev 경로)으로 각각 분리해서 나간다.
// 배포 상세는 docker-compose.prod.yml / docker-compose.dev.yml 과 infra/jenkins/README.md 참고.
pipeline {
    agent any

    options {
        // 빌드 이력이 무한정 쌓이면 Jenkins 디스크가 찬다.
        buildDiscarder(logRotator(numToKeepStr: '20'))
        // 무언가 매달려 있을 때 executor 를 영원히 점유하지 않게 한다.
        timeout(time: 20, unit: 'MINUTES')
        // 같은 브랜치의 빌드가 겹치면 배포가 시간을 역행할 수 있다 — 머지가 연달아
        // 들어와 빌드 두 개가 동시에 돌면, 먼저 시작한(= 옛 소스) 빌드가 나중에
        // 끝나면서 그게 최종 배포본이 된다. 각 빌드는 자기 workspace 소스로
        // compose up 을 하므로 도착 순서가 아니라 완료 순서가 결과를 정한다.
        //
        // 이건 잡 단위 옵션이다. Multibranch 는 브랜치마다 별도 잡이라
        // develop 잡과 main 잡이 겹치는 것은 이걸로 막지 못한다 — 그쪽은
        // Frontend Build / AI Build 의 태그 분리로 막는다.
        disableConcurrentBuilds()
        // 콘솔 로그에 타임스탬프. 어느 스테이지가 느린지 바로 보인다.
        timestamps()
    }

    stages {
        stage('Checkout') {
            steps {
                // Multibranch Pipeline 이 트리거한 그 브랜치를 그대로 가져온다.
                checkout scm
            }
        }

        stage('Build') {
            steps {
                // Gradle 프로젝트는 backend/ 아래에 있다. 루트에서 gradlew 를 찾으면 실패한다.
                dir('backend') {
                    // clean 은 일부러 넣지 않는다 — 증분 빌드가 훨씬 빠르고,
                    // 캐시가 꼬이면 Jenkins UI 에서 "Workspace Wipe Out" 하면 된다.
                    //
                    // assemble 이 아니라 bootJar 인 이유: Deploy 가 쓰는 산출물이
                    // 부트 jar 하나뿐이라 만들려는 대상을 명시한다.
                    sh './gradlew --no-daemon bootJar'
                }
            }
        }

        stage('Test') {
            steps {
                dir('backend') {
                    // src/test/resources/application.yml 이 H2 를 쓰므로
                    // 이 서버에 PostgreSQL 이 없어도 된다.
                    sh './gradlew --no-daemon test'
                }
            }
            post {
                // 테스트가 실패해도 리포트는 남겨야 원인을 본다. always 인 이유.
                always {
                    junit testResults: 'backend/build/test-results/test/*.xml',
                          allowEmptyResults: true
                }
            }
        }

        stage('Frontend Build') {
            steps {
                // 프론트엔드는 Jenkins 컨테이너에 pnpm 이 없어서 gradlew 처럼 호스트에서
                // 직접 빌드할 수 없다. 대신 이미지 빌드 자체(pnpm install → pnpm build)가
                // Dockerfile 안에서 일어나므로, 여기서 미리 이미지를 만들어 실패 지점을
                // Deploy 단계와 분리한다. 실행(pnpm start)은 Deploy 의 docker compose 가 담당한다.
                //
                // 태그가 :latest 가 아니라 :ci 인 이유 — secome-web:latest 는
                // docker-compose.prod.yml 이 web 컨테이너를 만들 때 해석하는 이름이다.
                // 이 스테이지는 when 이 없어서 모든 브랜치에서 도는데(머지 전에 프론트
                // 빌드가 깨진 걸 잡는 게 목적이라 그래야 한다), 그러면 develop 빌드가
                // prod 배포 이름표를 자기 이미지로 옮겨 버린다. 이름표만 옮기는 것이라
                // 그 순간 prod 는 멀쩡하지만, 다음에 그 이름이 해석될 때
                // (--build 없는 compose up, 또는 main Deploy 의 빌드~컨테이너 생성 사이)
                // develop 빌드가 그대로 prod 에 올라간다.
                //
                // :ci 는 아무도 배포하지 않는 검증 전용 이름이라 브랜치끼리 겹쳐 써도
                // 무해하다. 여기서 확인하려는 건 "빌드가 되느냐" 하나뿐이다.
                sh 'docker build -t secome-web:ci ./frontend'
            }
        }

        stage('AI Build') {
            steps {
                // Frontend Build 와 같은 이유 — 이미지 빌드 실패를 Deploy 와 분리해서,
                // main 에 머지되기 전에 ai/Dockerfile·requirements 가 깨진 걸 잡는다.
                //
                // 임베딩을 GMS API 로만 처리해서 의존성이 가볍다(torch 없음).
                // 여기 빌드가 갑자기 몇 분씩 길어지면 무거운 ML 패키지가 딸려온 것이니 확인할 것.
                //
                // :latest 를 쓰지 않는 이유는 Frontend Build 와 같다 —
                // secome-ai:latest 는 prod 배포 이름이라 여기서 건드리면 안 된다.
                sh 'docker build -t secome-ai:ci ./ai'
            }
        }

        stage('Deploy') {
            // main 에서만 배포한다. 이 조건이 핵심 안전장치다 —
            // 이 파이프라인은 docker.sock 을 쥐고 있어서 호스트에 대해 사실상 root 다.
            when { branch 'main' }
            steps {
                withCredentials([file(credentialsId: 'secome-prod-env', variable: 'ENV_FILE')]) {
                    sh '''
                        cp "$ENV_FILE" .env
                        # --remove-orphans: compose 파일에서 서비스를 빼도(mysql -> postgres
                        # 전환 때처럼) 컨테이너가 EC2 에 orphan 으로 계속 남는다. 이게 없어서
                        # secome-mysql 을 수동으로 SSH 들어가 지워야 했다.
                        docker compose -p secome -f docker-compose.prod.yml up -d --build --remove-orphans
                    '''
                }

                // 컨테이너가 "떴다"와 "동작한다"는 다르다. 환경변수가 하나라도 비면
                // prod 프로파일은 부팅에 실패하는데 up -d 는 그걸 성공으로 본다.
                // secome-web / secome-ai 도 같이 확인한다 — 하나만 크래시 나도
                // SUCCESS 로 판정되던 문제를 막기 위함.
                sh '''
                    for i in $(seq 1 30); do
                        api_status=$(docker inspect -f '{{.State.Health.Status}}' secome-api 2>/dev/null || echo none)
                        web_status=$(docker inspect -f '{{.State.Health.Status}}' secome-web 2>/dev/null || echo none)
                        ai_status=$(docker inspect -f '{{.State.Health.Status}}' secome-ai 2>/dev/null || echo none)
                        echo "[$i/30] api: $api_status, web: $web_status, ai: $ai_status"
                        if [ "$api_status" = "healthy" ] && [ "$web_status" = "healthy" ] && [ "$ai_status" = "healthy" ]; then
                            echo "배포 성공"; exit 0
                        fi
                        if [ "$api_status" = "unhealthy" ]; then
                            docker logs --tail 80 secome-api; exit 1
                        fi
                        if [ "$web_status" = "unhealthy" ]; then
                            docker logs --tail 80 secome-web; exit 1
                        fi
                        if [ "$ai_status" = "unhealthy" ]; then
                            docker logs --tail 80 secome-ai; exit 1
                        fi
                        sleep 5
                    done
                    echo "타임아웃 — 앱이 healthy 가 되지 않았다"
                    docker logs --tail 80 secome-api
                    docker logs --tail 80 secome-web
                    docker logs --tail 80 secome-ai
                    exit 1
                '''
            }
            post {
                always { sh 'rm -f .env' }
            }
        }

        stage('Deploy Dev') {
            // develop 은 완전히 분리된 dev 스택(secome-dev)으로 배포한다 - project name,
            // 컨테이너 이름, 포트가 prod 와 달라서 같은 EC2 안에서 서로 안 건드린다.
            when { branch 'develop' }
            steps {
                withCredentials([file(credentialsId: 'secome-dev-env', variable: 'ENV_FILE')]) {
                    sh '''
                        cp "$ENV_FILE" .env.dev
                        docker compose -p secome-dev -f docker-compose.dev.yml --env-file .env.dev up -d --build --remove-orphans
                    '''
                }

                // prod Deploy 와 같은 이유로 secome-ai-dev 도 같이 확인한다 — 하나만
                // 크래시 나도 배포가 성공으로 보이면 안 된다.
                sh '''
                    for i in $(seq 1 30); do
                        api_status=$(docker inspect -f '{{.State.Health.Status}}' secome-api-dev 2>/dev/null || echo none)
                        web_status=$(docker inspect -f '{{.State.Health.Status}}' secome-web-dev 2>/dev/null || echo none)
                        ai_status=$(docker inspect -f '{{.State.Health.Status}}' secome-ai-dev 2>/dev/null || echo none)
                        echo "[$i/30] api: $api_status, web: $web_status, ai: $ai_status"
                        if [ "$api_status" = "healthy" ] && [ "$web_status" = "healthy" ] && [ "$ai_status" = "healthy" ]; then
                            echo "배포 성공"; exit 0
                        fi
                        if [ "$api_status" = "unhealthy" ]; then
                            docker logs --tail 80 secome-api-dev; exit 1
                        fi
                        if [ "$web_status" = "unhealthy" ]; then
                            docker logs --tail 80 secome-web-dev; exit 1
                        fi
                        if [ "$ai_status" = "unhealthy" ]; then
                            docker logs --tail 80 secome-ai-dev; exit 1
                        fi
                        sleep 5
                    done
                    echo "타임아웃 — 앱이 healthy 가 되지 않았다"
                    docker logs --tail 80 secome-api-dev
                    docker logs --tail 80 secome-web-dev
                    docker logs --tail 80 secome-ai-dev
                    exit 1
                '''
            }
            post {
                always { sh 'rm -f .env.dev' }
            }
        }
    }

    post {
        success {
            echo "✅ ${env.BRANCH_NAME} #${env.BUILD_NUMBER} 통과"
        }
        failure {
            echo "❌ ${env.BRANCH_NAME} #${env.BUILD_NUMBER} 실패 — 콘솔 로그 확인"
        }
        cleanup {
            // 다음 빌드를 위해 workspace 를 비운다.
            // 배포 스테이지에서 .env 를 다루게 되면 이 정리가 특히 중요해진다.
            cleanWs()
        }
    }
}
