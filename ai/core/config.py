import os
from pathlib import Path

# 프로젝트 최상단 디렉토리 기준
BASE_DIR = Path(__file__).parent.parent

# 모델 폴더 경로
MODEL_DIR = str(BASE_DIR / "model")
