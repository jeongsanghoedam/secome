FROM python:3.11-slim

WORKDIR /app

# HEALTHCHECK 에서 쓰는 curl
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && apt-get clean && rm -rf /var/lib/apt/lists/*

# 패키지 먼저 복사 후 설치 (도커 캐시 최적화)
#
# requirements-local.txt(sentence-transformers/torch)는 일부러 설치하지 않는다.
# torch 는 CUDA 의존성까지 2GB 를 넘고 EMBEDDING_BACKEND=gms 로 도는 컨테이너에서는
# 쓰이지 않는다. 컨테이너에서 로컬 bge-m3 를 써야 한다면 아래 줄을
# `-r requirements-local.txt` 로 바꾸고 model/ 을 볼륨으로 마운트해야 한다.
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
