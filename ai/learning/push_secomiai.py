import os
from pathlib import Path
from dotenv import load_dotenv
from huggingface_hub import HfApi

# 프로젝트 루트(S15P11E105)의 .env 파일 로드
env_path = Path(__file__).parent.parent / ".env"
load_dotenv(dotenv_path=env_path)

repo_id = "tnscjf3146/secomiAi"
token = os.getenv("HUGGINGFACE_TOKEN")

# 양자화가 완료된 quan 폴더를 푸시 대상으로 지정
local_dir = str(Path(__file__).parent / "quan")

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
