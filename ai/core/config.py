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
GMS_TRANSCRIPTION_URL = f"{GMS_BASE_URL}/audio/transcriptions"

# 하위 호환용 별칭 (기존 코드에서 GMS_API_URL 참조)
GMS_API_URL = GMS_CHAT_URL

# ---------------------------------------------------------
# LLM 모델 규격 (GMS 프록시)
#   - 실시간 챗봇(Light)            : gpt-4.1-mini (system 역할 + max_tokens/temperature)
#   - 회의 요약/문서 생성(Heavy)     : gpt-5 (developer 역할, max_tokens/temperature 미지원)
#
# 두 경로의 요청 형식이 다르므로 값을 서로 바꿔 넣으면 안 된다.
#   SUMMARY_MODEL : gpt-5 계열만. gpt-5 / gpt-5-mini / gpt-5-nano 는 요청 형식이
#                   동일해서(developer 역할, json_object 모드 지원) 값만 바꿔 끼우면 된다.
#                   개발/테스트에는 gpt-5-nano 권장. 실측(2026-07-29, 요약/문서 9케이스)
#                   으로 전체 소요가 381초 → 266초(약 1.4배)였고, 케이스별로는
#                   0.9~2.2배로 편차가 크다. 지연보다 토큰 단가 절감이 주된 이득이다.
#   CHAT_MODEL    : max_tokens/temperature 를 받는 모델만. gpt-5 계열은 이 둘을
#                   거부하므로 넣으면 chat 경로 전체가 502 로 떨어진다.
#
# 둘 다 모듈 로드 시 한 번만 읽는다. 값을 바꿨으면 서버를 재시작해야 반영된다.
# ---------------------------------------------------------
CHAT_MODEL = os.getenv("GMS_CHAT_MODEL", "gpt-4.1-mini")
SUMMARY_MODEL = os.getenv("GMS_SUMMARY_MODEL", "gpt-5")

# STT(음성→텍스트) 모델. 위 둘과 달리 환경변수로 빼지 않았다 —
# GMS 프록시에 갈아 끼울 대안이 없어서 상수로 두는 게 낫다.
STT_MODEL = "whisper-1"

# ---------------------------------------------------------
# RAG 임베딩 (GMS 프록시의 OpenAI 임베딩)
#   로컬 임베딩(BAAI/bge-m3 + sentence-transformers) 경로는 제거했다.
#   torch 가 CUDA 의존성까지 2GB 를 넘고 모델이 RAM 에 2.3GB 를 상주하는데,
#   운영 EC2 는 Jenkins/Spring/Node/Postgres 를 이미 얹고 있어 감당이 안 된다.
#   GPU 도 없어 CPU 추론이라 GMS API 왕복보다 오히려 느리다.
#
#   모델을 바꿔 차원이 달라지면 document_chunks 를 재생성해야 한다.
# ---------------------------------------------------------
EMBEDDING_MODEL = os.getenv("GMS_EMBEDDING_MODEL", "text-embedding-3-small")
EMBEDDING_DIM = int(os.getenv("EMBEDDING_DIM", "1536"))

# 챗봇(경량 모델) 파라미터
CHAT_MAX_TOKENS = int(os.getenv("GMS_CHAT_MAX_TOKENS", "4096"))
CHAT_TEMPERATURE = float(os.getenv("GMS_CHAT_TEMPERATURE", "0.3"))

# RAG 검색 시 컨텍스트로 붙일 문서 조각 개수
RAG_TOP_K = int(os.getenv("RAG_TOP_K", "5"))

# ---------------------------------------------------------
# RAG 관련도 컷라인 (코사인 거리, 0 = 동일 / 2 = 정반대)
#
# 이게 없으면 아무리 먼 조각이라도 top_k 를 채워 프롬프트에 들어간다. 문서가 몇 개일
# 때는 상관없지만, 조각이 수백 개가 되면 "그럴듯하게 관련 있어 보이는 무관한 조각" 이
# 섞여 들어와 모델이 옛날 결정이나 딴 얘기를 근거로 답한다.
#
#   RAG_MAX_DISTANCE     절대 바닥. 이보다 멀면 무조건 버린다.
#                        느슨하게 잡아 "완전 무관" 만 걸러내는 용도다.
#   RAG_RELATIVE_WINDOW  1등과의 거리 차. 1등이 0.62 이고 창이 0.08 이면 0.70 까지만 남는다.
#                        질문마다 자동으로 적응해서 절대값보다 안정적이다.
#
# **지금은 둘 다 2.0 = 사실상 무필터다.** 실측 없이 숫자를 정하면 지금 있는 문서
# 몇 개에만 맞는 값이 나온다. 실제 회의록이 쌓인 뒤 dev/rag_distances.py 로 분포를
# 보고 정할 것 — 구조는 들어가 있으니 이 두 값만 바꾸면 된다.
#
# 참고(문서 3개 실측): 관련 조각 거리 0.61~0.64, 무관 0.69~0.76. 간격이 0.05~0.08
# 밖에 안 돼서 절대값만으로는 위태롭다. 그래서 상대 창을 같이 둔다.
# ponytail: 미측정 상태의 무필터 기본값. 실데이터 들어오면 재고 좁힐 것.
RAG_MAX_DISTANCE = float(os.getenv("RAG_MAX_DISTANCE", "2.0"))
RAG_RELATIVE_WINDOW = float(os.getenv("RAG_RELATIVE_WINDOW", "2.0"))
