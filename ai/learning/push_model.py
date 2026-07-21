import os
from pathlib import Path
from dotenv import load_dotenv
from huggingface_hub import HfApi

# 파일 위치(learning)를 기준으로 .env 로드
env_path = Path(__file__).parent / ".env"
load_dotenv(dotenv_path=env_path)

repo_id = os.getenv("MODEL_REPO_ID")
token = os.getenv("HUGGINGFACE_TOKEN")
local_dir = str(Path(__file__).parent / "model") # 학습 후 업데이트된 모델이 저장되어 있는 폴더

if not os.path.exists(local_dir):
    print(f"오류: 업로드할 '{local_dir}' 폴더가 없습니다.")
    exit(1)

print(f"Pushing '{local_dir}' to Hugging Face Hub ('{repo_id}')...")

api = HfApi(token=token)

# 폴더 전체를 허깅페이스 리포지토리에 업로드
api.upload_folder(
    folder_path=local_dir,
    repo_id=repo_id,
    repo_type="model"
)

print(f"업로드 완료! (https://huggingface.co/{repo_id})")
