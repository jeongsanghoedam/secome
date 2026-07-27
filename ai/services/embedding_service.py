import logging
import httpx
from fastapi import HTTPException

from core.config import GMS_KEY, GMS_EMBEDDING_URL, EMBEDDING_MODEL

logger = logging.getLogger("embedding_service")

_HEADERS = {
    "Content-Type": "application/json",
    "Authorization": f"Bearer {GMS_KEY}",
}


def to_pgvector(vec: list[float]) -> str:
    """asyncpg에 문자열 캐스팅($1::vector)으로 넘기기 위한 pgvector 리터럴 표현."""
    return "[" + ",".join(f"{x:.8f}" for x in vec) + "]"


async def embed_texts(texts: list[str]) -> list[list[float]]:
    """
    여러 텍스트를 한 번에 임베딩한다. 반환 순서는 입력 순서와 동일하다.
    GMS 프록시의 OpenAI 임베딩(text-embedding-3-small, 1536차원)만 사용한다.
    """
    if not texts:
        return []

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


async def embed_text(text: str) -> list[float]:
    """단일 텍스트 임베딩."""
    result = await embed_texts([text])
    if not result:
        raise HTTPException(status_code=502, detail="임베딩 생성에 실패했습니다.")
    return result[0]
