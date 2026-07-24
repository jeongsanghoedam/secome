FROM python:3.11-slim

WORKDIR /app

# torch / sentence-transformers 런타임에 필요한 시스템 라이브러리
RUN apt-get update && apt-get install -y --no-install-recommends libgomp1 curl \
    && apt-get clean && rm -rf /var/lib/apt/lists/*

# 패키지 먼저 복사 후 설치 (도커 캐시 최적화)
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# 소스코드 전체 복사 (.dockerignore 에 명시된 파일 제외)
COPY . .

# FastAPI 포트
EXPOSE 7777

# 헬스체크
HEALTHCHECK --interval=10s --timeout=3s --start-period=20s --retries=5 \
    CMD curl -fsS http://localhost:7777/health || exit 1

# uvicorn 으로 FastAPI 실행
CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "7777"]
