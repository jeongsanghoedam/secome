FROM python:3.11-slim

# 필요한 패키지(curl) 설치 및 Ollama 코어 설치
RUN apt-get update && apt-get install -y curl \
    && curl -fsSL https://ollama.com/install.sh | sh \
    && apt-get clean \
    && rm -rf /var/lib/apt/lists/*

# 작업 디렉토리 설정
WORKDIR /app

# 패키지 먼저 복사 후 설치 (도커 캐시 최적화)
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# 소스코드 전체 복사 (.dockerignore에서 명시된 파일 제외)
COPY . .

# 실행 권한 부여
RUN chmod +x start.sh

# FastAPI(7777) 및 Ollama(11434) 포트 노출
EXPOSE 7777 11434

# 커스텀 진입점 스크립트 실행
CMD ["./start.sh"]
