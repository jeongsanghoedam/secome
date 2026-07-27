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
# RAG 임베딩 (GMS 프록시의 OpenAI 임베딩)
#   로컬 임베딩(BAAI/bge-m3 + sentence-transformers) 경로는 제거했다.
#   torch 가 CUDA 의존성까지 2GB 를 넘고 모델이 RAM 에 2.3GB 를 상주하는데,
#   운영 EC2 는 Jenkins/Spring/Node/Postgres 를 이미 얹고 있어 감당이 안 된다.
#   GPU 도 없어 CPU 추론이라 GMS API 왕복보다 오히려 느리다.
#
#   모델을 바꿔 차원이 달라지면 document_embeddings 를 재생성해야 한다.
# ---------------------------------------------------------
EMBEDDING_MODEL = os.getenv("GMS_EMBEDDING_MODEL", "text-embedding-3-small")
EMBEDDING_DIM = int(os.getenv("EMBEDDING_DIM", "1536"))

# 챗봇(nano) 파라미터
CHAT_MAX_TOKENS = int(os.getenv("GMS_CHAT_MAX_TOKENS", "4096"))
CHAT_TEMPERATURE = float(os.getenv("GMS_CHAT_TEMPERATURE", "0.3"))

# RAG 검색 시 컨텍스트로 붙일 문서 청크 개수
RAG_TOP_K = int(os.getenv("RAG_TOP_K", "5"))

# 테스트용 브라우저 UI(HTML 테스터) 노출 여부. 운영 환경에서는 기본 비활성화.
ENABLE_TEST_UI = os.getenv("ENABLE_TEST_UI", "false").lower() in ("1", "true", "yes")
