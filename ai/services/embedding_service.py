import os
import asyncio
import logging
import httpx
from fastapi import HTTPException

from core.config import (
    GMS_KEY, GMS_EMBEDDING_URL,
    EMBEDDING_BACKEND, EMBEDDING_MODEL,
    LOCAL_EMBEDDING_MODEL, LOCAL_EMBEDDING_PATH,
)

logger = logging.getLogger("embedding_service")

_HEADERS = {
    "Content-Type": "application/json",
    "Authorization": f"Bearer {GMS_KEY}",
}

# 로컬 임베딩 모델(SentenceTransformer) 지연 로딩 캐시
_local_model = None


def to_pgvector(vec: list[float]) -> str:
    """asyncpg에 문자열 캐스팅($1::vector)으로 넘기기 위한 pgvector 리터럴 표현."""
    return "[" + ",".join(f"{x:.8f}" for x in vec) + "]"


# ---------------------------------------------------------
# 로컬 임베딩 (BAAI/bge-m3, sentence-transformers)
# ---------------------------------------------------------

def _get_local_model():
    """
    로컬 임베딩 모델을 한 번만 로드해 재사용한다.
    - download_embedding_model.py 로 받아둔 로컬 경로가 있으면 그걸 로드하고,
      없으면 HuggingFace 모델명으로 (필요 시 자동 다운로드) 로드한다.
    """
    global _local_model
    if _local_model is None:
        try:
            from sentence_transformers import SentenceTransformer
        except ImportError as e:
            raise HTTPException(
                status_code=500,
                detail="로컬 임베딩을 쓰려면 sentence-transformers 설치가 필요합니다.",
            ) from e

        source = LOCAL_EMBEDDING_PATH if os.path.isdir(LOCAL_EMBEDDING_PATH) else LOCAL_EMBEDDING_MODEL
        logger.info("로컬 임베딩 모델 로드: %s", source)
        print(f"⏳ 로컬 임베딩 모델 로드 중: {source}")
        _local_model = SentenceTransformer(source)
        print("✅ 로컬 임베딩 모델 로드 완료")
    return _local_model


def _encode_local(texts: list[str]) -> list[list[float]]:
    """블로킹 인코딩(스레드에서 실행). bge 권장대로 정규화(normalize)한다."""
    model = _get_local_model()
    vecs = model.encode(texts, normalize_embeddings=True, convert_to_numpy=True)
    return [v.tolist() for v in vecs]


async def _embed_texts_local(texts: list[str]) -> list[list[float]]:
    # model.encode는 CPU/GPU 바운드라 이벤트 루프를 막지 않도록 스레드로 넘긴다.
    return await asyncio.to_thread(_encode_local, texts)


# ---------------------------------------------------------
# GMS 임베딩 (OpenAI 프록시)
# ---------------------------------------------------------

async def _embed_texts_gms(texts: list[str]) -> list[list[float]]:
    payload = {"model": EMBEDDING_MODEL, "input": texts}
    async with httpx.AsyncClient(timeout=60.0) as client:
        try:
            resp = await client.post(GMS_EMBEDDING_URL, headers=_HEADERS, json=payload)
            resp.raise_for_status()
            data = resp.json()
        except Exception:
            logger.exception("GMS 임베딩 API 호출 오류")
            raise HTTPException(status_code=502, detail="임베딩 생성 중 오류가 발생했습니다.")

    items = sorted(data.get("data", []), key=lambda d: d.get("index", 0))
    return [item["embedding"] for item in items]


# ---------------------------------------------------------
# 공개 API
# ---------------------------------------------------------

async def embed_texts(texts: list[str]) -> list[list[float]]:
    """
    여러 텍스트를 한 번에 임베딩한다. 반환 순서는 입력 순서와 동일하다.
    EMBEDDING_BACKEND 설정에 따라 로컬(bge-m3) 또는 GMS 경로를 사용한다.
    """
    if not texts:
        return []
    if EMBEDDING_BACKEND == "gms":
        return await _embed_texts_gms(texts)
    return await _embed_texts_local(texts)


async def embed_text(text: str) -> list[float]:
    """단일 텍스트 임베딩."""
    result = await embed_texts([text])
    if not result:
        raise HTTPException(status_code=502, detail="임베딩 생성에 실패했습니다.")
    return result[0]
