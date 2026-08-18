"""
GMS(외부 LLM 프록시) 호출 공용 코드.

기능별 서비스(chat / meetings / documents)가 공통으로 쓰는 저수준 계층이다.
여기서는 프롬프트를 만들지 않는다 — 조립은 각 기능의 service.py 가 한다.
"""
import json
import logging
from typing import IO, Optional

import httpx
from fastapi import HTTPException

from core.config import (
    CHAT_MAX_TOKENS,
    CHAT_MODEL,
    CHAT_TEMPERATURE,
    GMS_KEY,
    GMS_CHAT_URL,
    GMS_TRANSCRIPTION_URL,
    STT_MODEL,
    SUMMARY_MODEL,
)

logger = logging.getLogger("llm.client")

CHAT_URL = GMS_CHAT_URL
GMS_HEADERS = {
    "Content-Type": "application/json",
    "Authorization": f"Bearer {GMS_KEY}",
}

# multipart 요청에는 위 GMS_HEADERS 를 쓰면 안 된다. 거기엔 Content-Type: application/json
# 이 박혀 있는데, multipart 의 Content-Type 은 boundary 를 포함해야 해서 httpx 가 직접
# 만들어야 한다. 그래서 인증 헤더만 담은 상수를 따로 둔다.
GMS_AUTH_HEADERS = {"Authorization": f"Bearer {GMS_KEY}"}

TRANSCRIPTION_URL = GMS_TRANSCRIPTION_URL

# gpt-5 추론은 지연이 길 수 있어 타임아웃을 넉넉히 둔다.
SUMMARY_TIMEOUT_SECONDS = 180.0
# 챗봇(mini)은 응답이 빠르다. 도구 호출 루프가 여러 번 돌아도 이 안에서 끝난다.
CHAT_TIMEOUT_SECONDS = 60.0
# 긴 녹음은 변환에 수 분이 걸린다.
TRANSCRIPTION_TIMEOUT_SECONDS = 300.0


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


async def call_chat_model(system_prompt: str, user_prompt: str, json_mode: bool = False) -> str:
    """
    Light 모델(gpt-4.1-mini) 단발 호출. 도구(Function Calling)는 붙이지 않는다.

    gpt-5 와 달리 'system' 역할을 쓰고 max_tokens/temperature 를 받는다.
    도구 루프가 필요한 챗봇은 chat/service.py 가 따로 돈다.
    """
    payload = {
        "model": CHAT_MODEL,
        "messages": [
            {"role": "system", "content": system_prompt},
            {"role": "user", "content": user_prompt},
        ],
        "max_tokens": CHAT_MAX_TOKENS,
        "temperature": CHAT_TEMPERATURE,
    }
    if json_mode:
        payload["response_format"] = {"type": "json_object"}

    async with httpx.AsyncClient(timeout=CHAT_TIMEOUT_SECONDS) as client:
        try:
            resp = await client.post(CHAT_URL, headers=GMS_HEADERS, json=payload)
            resp.raise_for_status()
            data = resp.json()
        except Exception:
            logger.exception("GMS API(mini) 호출 오류")
            raise HTTPException(status_code=502, detail="AI 응답 생성 중 오류가 발생했습니다.")

    choices = data.get("choices") or []
    if not choices:
        raise HTTPException(status_code=502, detail="AI 응답이 비어 있습니다.")
    return choices[0].get("message", {}).get("content", "") or ""


async def transcribe_audio(filename: str, content: IO[bytes], language: Optional[str] = None) -> dict:
    """
    whisper-1(STT) 호출. verbose_json 으로 받아 구간 타임스탬프까지 얻는다.

    기본 json 은 {"text": ...} 만 주므로 타임스탬프가 없다. 응답 형식이 utterances 로
    고정이라 호출자가 형식을 고를 이유가 없어, 여기서 verbose_json 으로 못 박는다.

    filename 은 확장자가 반드시 있어야 한다 — OpenAI 는 파일 '이름의 확장자' 로 오디오
    포맷을 판별해서, 확장자가 없으면 Invalid file format 이 난다.
    content 는 파일 객체를 그대로 넘겨 스트리밍한다 (수십 MB 를 메모리에 올리지 않는다).
    """
    data = {"model": STT_MODEL, "response_format": "verbose_json"}
    if language:
        data["language"] = language

    files = {"file": (filename, content, "application/octet-stream")}

    async with httpx.AsyncClient(timeout=TRANSCRIPTION_TIMEOUT_SECONDS) as client:
        try:
            resp = await client.post(
                TRANSCRIPTION_URL, headers=GMS_AUTH_HEADERS, files=files, data=data
            )
            resp.raise_for_status()
            return resp.json()
        except httpx.HTTPStatusError as e:
            # whisper 의 오류 본문에 원인이 담겨 있다(형식 오류, 25MB 초과 등).
            # 502 로 감싸도 로그에는 남겨야 디버깅이 된다.
            logger.error(
                "GMS API(whisper-1) 오류 status=%s body=%s",
                e.response.status_code,
                e.response.text[:500],
            )
            raise HTTPException(status_code=502, detail="STT 변환 중 오류가 발생했습니다.")
        except Exception:
            logger.exception("GMS API(whisper-1) 호출 오류")
            raise HTTPException(status_code=502, detail="STT 변환 중 오류가 발생했습니다.")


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
