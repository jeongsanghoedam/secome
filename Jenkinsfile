// secome CI 파이프라인.
// 지금은 빌드/테스트까지만 한다. 배포(CD) 스테이지는 이 파이프라인이 안정적으로
// 초록불이 된 뒤에 when { branch 'main' } 을 달아서 추가한다.
pipeline {
    agent any

    options {
        // 빌드 이력이 무한정 쌓이면 Jenkins 디스크가 찬다.
        buildDiscarder(logRotator(numToKeepStr: '20'))
        // 무언가 매달려 있을 때 executor 를 영원히 점유하지 않게 한다.
        timeout(time: 20, unit: 'MINUTES')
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
                    sh './gradlew --no-daemon assemble'
                }
            }
        }

        stage('Test') {
            steps {
                dir('backend') {
                    // src/test/resources/application.yml 이 H2 를 쓰므로
                    // 이 서버에 MySQL 이 없어도 된다.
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
