"""
RAG용 로컬 임베딩 모델(BAAI/bge-m3)을 HuggingFace에서 내려받아 로컬 디렉토리에 저장한다.

사용법 (ai/ 디렉토리에서):
    python scripts/download_embedding_model.py

저장 위치는 core/config.py 의 LOCAL_EMBEDDING_PATH (기본: ai/model/bge-m3).
저장된 디렉토리는 서비스 기동 시 embedding_service 가 그대로 로드한다.
(ai/.gitignore 의 /model/ 규칙으로 Git 에는 올라가지 않는다.)
"""
import os
import sys

# 이 스크립트를 ai/scripts/ 어디서 실행하든 core 패키지를 import 할 수 있게 ai/ 를 경로에 추가
AI_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AI_DIR)

from core.config import LOCAL_EMBEDDING_MODEL, LOCAL_EMBEDDING_PATH  # noqa: E402


def main():
    # 비공개/게이트 모델 대비: .env 의 HUGGINGFACE_TOKEN 이 있으면 HF 인증에 사용
    hf_token = os.getenv("HUGGINGFACE_TOKEN")
    if hf_token:
        os.environ.setdefault("HF_TOKEN", hf_token)

    try:
        from sentence_transformers import SentenceTransformer
    except ImportError:
        print("❌ sentence-transformers 가 설치되어 있지 않습니다. 먼저 실행하세요:")
        print("   pip install -r requirements.txt")
        sys.exit(1)

    print(f"⏳ HuggingFace 에서 '{LOCAL_EMBEDDING_MODEL}' 다운로드 중... (최초 1회, 수 GB 소요)")
    model = SentenceTransformer(LOCAL_EMBEDDING_MODEL)

    os.makedirs(os.path.dirname(LOCAL_EMBEDDING_PATH), exist_ok=True)
    model.save(LOCAL_EMBEDDING_PATH)

    dim = model.get_sentence_embedding_dimension()
    print(f"✅ 저장 완료: {LOCAL_EMBEDDING_PATH}")
    print(f"   임베딩 차원: {dim}  (config.py 의 EMBEDDING_DIM 과 일치해야 함)")


if __name__ == "__main__":
    main()
