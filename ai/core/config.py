from pathlib import Path
import os
from dotenv import load_dotenv

# 프로젝트 최상단 디렉토리 기준 (ai 폴더 내부)
BASE_DIR = Path(__file__).parent.parent

# S15P11E105 루트 디렉토리의 .env 로드
ENV_PATH = BASE_DIR.parent / ".env"
load_dotenv(dotenv_path=ENV_PATH)

# ---------------------------------------------------------
# GMS API 설정 (외부 LLM 프록시)
# ---------------------------------------------------------
GMS_KEY = os.getenv("GMS_KEY", "")
GMS_BASE_URL = os.getenv("GMS_BASE_URL", "https://gms.ssafy.io/gmsapi/api.openai.com/v1")
GMS_CHAT_URL = f"{GMS_BASE_URL}/chat/completions"
GMS_EMBEDDING_URL = f"{GMS_BASE_URL}/embeddings"

# 하위 호환용 별칭 (기존 코드에서 GMS_API_URL 참조)
GMS_API_URL = GMS_CHAT_URL

# ---------------------------------------------------------
# LLM 모델 규격 (GMS 프록시)
#   - 실시간 챗봇/식순 즉시요약(Light) : gpt-4.1-nano (system 역할 + max_tokens/temperature)
#   - 회의 후 요약/문서 갱신(Heavy)     : gpt-5 (developer 역할, max_tokens/temperature 미지원)
# ---------------------------------------------------------
CHAT_MODEL = os.getenv("GMS_CHAT_MODEL", "gpt-4.1-nano")
SUMMARY_MODEL = os.getenv("GMS_SUMMARY_MODEL", "gpt-5")

# ---------------------------------------------------------
# RAG 임베딩 백엔드
#   - "local" : HuggingFace BAAI/bge-m3 를 로컬에 받아 사용 (기본, 1024차원)
#   - "gms"   : GMS 프록시의 OpenAI 임베딩(text-embedding-3-small, 1536차원)
#   백엔드를 바꾸면 차원이 달라지므로 document_embeddings 테이블을 재생성해야 한다.
# ---------------------------------------------------------
EMBEDDING_BACKEND = os.getenv("EMBEDDING_BACKEND", "local").lower()

# 로컬(bge-m3) 설정
LOCAL_EMBEDDING_MODEL = os.getenv("LOCAL_EMBEDDING_MODEL", "BAAI/bge-m3")
# download_embedding_model.py 가 모델을 저장/로드하는 로컬 디렉토리 (git 미추적: /model/)
LOCAL_EMBEDDING_PATH = os.getenv("LOCAL_EMBEDDING_PATH", str(BASE_DIR / "model" / "bge-m3"))

# GMS 임베딩 설정 (EMBEDDING_BACKEND=gms 일 때)
GMS_EMBEDDING_MODEL = os.getenv("GMS_EMBEDDING_MODEL", "text-embedding-3-small")

if EMBEDDING_BACKEND == "gms":
    EMBEDDING_MODEL = GMS_EMBEDDING_MODEL
    EMBEDDING_DIM = int(os.getenv("EMBEDDING_DIM", "1536"))
else:
    EMBEDDING_MODEL = LOCAL_EMBEDDING_MODEL
    EMBEDDING_DIM = int(os.getenv("EMBEDDING_DIM", "1024"))

# 챗봇(nano) 파라미터
CHAT_MAX_TOKENS = int(os.getenv("GMS_CHAT_MAX_TOKENS", "4096"))
CHAT_TEMPERATURE = float(os.getenv("GMS_CHAT_TEMPERATURE", "0.3"))

# RAG 검색 시 컨텍스트로 붙일 문서 청크 개수
RAG_TOP_K = int(os.getenv("RAG_TOP_K", "5"))

# 테스트용 브라우저 UI(HTML 테스터) 노출 여부. 운영 환경에서는 기본 비활성화.
ENABLE_TEST_UI = os.getenv("ENABLE_TEST_UI", "false").lower() in ("1", "true", "yes")
