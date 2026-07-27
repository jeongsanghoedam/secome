FROM python:3.11-slim

WORKDIR /app

# HEALTHCHECK 에서 쓰는 curl
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && apt-get clean && rm -rf /var/lib/apt/lists/*

# 패키지 먼저 복사 후 설치 (도커 캐시 최적화)
#
# 임베딩은 GMS API 로만 처리하므로 torch/sentence-transformers 가 없다.
# 덕분에 이미지가 수백 MB 에 머무르고 빌드도 1분 안에 끝난다.
# 여기에 무거운 ML 패키지를 다시 추가하기 전에 core/config.py 의 주석을 읽을 것.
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
