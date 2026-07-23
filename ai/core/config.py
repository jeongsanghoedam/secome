from pathlib import Path
import os
from dotenv import load_dotenv

# 프로젝트 최상단 디렉토리 기준 (ai 폴더 내부)
BASE_DIR = Path(__file__).parent.parent

# S15P11E105 루트 디렉토리의 .env 로드
ENV_PATH = BASE_DIR.parent / ".env"
load_dotenv(dotenv_path=ENV_PATH)

# 모델 폴더 경로
MODEL_DIR = str(BASE_DIR / "model")

# GMS API 설정
GMS_KEY = os.getenv("GMS_KEY", "")
GMS_API_URL = "https://gms.ssafy.io/gmsapi/api.openai.com/v1/chat/completions"

# 테스트용 브라우저 UI(HTML 테스터) 노출 여부. 운영 환경에서는 기본 비활성화.
ENABLE_TEST_UI = os.getenv("ENABLE_TEST_UI", "false").lower() in ("1", "true", "yes")
