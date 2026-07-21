import os
from pathlib import Path
from dotenv import load_dotenv
from huggingface_hub import snapshot_download

# 파일 위치(learning)를 기준으로 .env 로드
env_path = Path(__file__).parent / ".env"
load_dotenv(dotenv_path=env_path)

repo_id = os.getenv("MODEL_REPO_ID")
token = os.getenv("HUGGINGFACE_TOKEN")
local_dir = str(Path(__file__).parent / "model") # 로컬에서 사용할 통합 폴더명

print(f"Downloading '{repo_id}' to '{local_dir}'...")

# 모델 다운로드
downloaded_path = snapshot_download(
    repo_id=repo_id,
    local_dir=local_dir,
    local_dir_use_symlinks=False,
    token=token
)

print(f"다운로드 완료: {downloaded_path}")
