"""
GMS(외부 LLM 프록시) 호출 공용 코드.

기능별 서비스(chat / meetings / documents)가 공통으로 쓰는 저수준 계층이다.
여기서는 프롬프트를 만들지 않는다 — 조립은 각 기능의 service.py 가 한다.
"""
import json
import logging

import httpx
from fastapi import HTTPException

from core.config import GMS_KEY, GMS_CHAT_URL, SUMMARY_MODEL

logger = logging.getLogger("llm.client")

CHAT_URL = GMS_CHAT_URL
GMS_HEADERS = {
    "Content-Type": "application/json",
    "Authorization": f"Bearer {GMS_KEY}",
}

# gpt-5 추론은 지연이 길 수 있어 타임아웃을 넉넉히 둔다.
SUMMARY_TIMEOUT_SECONDS = 180.0
# 챗봇(nano)은 응답이 빠르다. 도구 호출 루프가 여러 번 돌아도 이 안에서 끝난다.
CHAT_TIMEOUT_SECONDS = 60.0


async def call_summary_model(developer_prompt: str, user_prompt: str, json_mode: bool = False) -> str:
    """
    요약/문서 생성용 Heavy 모델(gpt-5) 호출.
    gpt-5는 'developer' 역할을 쓰고 max_tokens/temperature를 받지 않는다.

    json_mode=True면 응답을 JSON 객체로 강제한다. (프롬프트에도 형식을 명시해야 한다)
    """
    payload = {
        "model": SUMMARY_MODEL,
        "messages": [
            {"role": "developer", "content": developer_prompt},
            {"role": "user", "content": user_prompt},
        ],
    }
    if json_mode:
        payload["response_format"] = {"type": "json_object"}

    async with httpx.AsyncClient(timeout=SUMMARY_TIMEOUT_SECONDS) as client:
        try:
            resp = await client.post(CHAT_URL, headers=GMS_HEADERS, json=payload)
            resp.raise_for_status()
            data = resp.json()
        except Exception:
            logger.exception("GMS API(gpt-5) 호출 오류")
            raise HTTPException(status_code=502, detail="AI 요약 생성 중 오류가 발생했습니다.")

    choices = data.get("choices") or []
    if not choices:
        raise HTTPException(status_code=502, detail="AI 응답이 비어 있습니다.")
    return choices[0].get("message", {}).get("content", "") or ""


def parse_json_object(raw: str) -> dict:
    """LLM 응답에서 JSON 객체를 꺼낸다. json_object 모드가 아니면 ```json 펜스가 붙어 올 수 있다."""
    text = (raw or "").strip()
    if text.startswith("```"):
        # ```json ... ``` 형태에서 가운데 블록만 남긴다.
        text = text.split("```")[1] if text.count("```") >= 2 else text.strip("`")
        if text.startswith("json"):
            text = text[4:]
        text = text.strip()

    parsed = json.loads(text)
    if not isinstance(parsed, dict):
        raise ValueError("JSON 객체가 아님")
    return parsed
