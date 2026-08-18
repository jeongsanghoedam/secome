"""
회의 세션 녹음 → 발화 배열.

스토리지의 서명된 URL 에서 오디오를 내려받아 whisper-1 로 변환하고, 구간 타임스탬프가
붙은 배열로 만든다. 프롬프트 조립이 없어서 service.py(요약 프롬프트 전담)와 분리했다.
"""
import logging
import os
import tempfile
from typing import IO, List, Optional, Tuple
from urllib.parse import unquote, urlparse

import httpx
from fastapi import HTTPException

from llm import client
from meetings.schemas import (
    SessionTranscribeRequest,
    SessionTranscribeResponse,
    Utterance,
)

logger = logging.getLogger("meetings.transcribe")

DOWNLOAD_TIMEOUT_SECONDS = 120.0

# 이 크기를 넘으면 디스크로 흘린다. 회의 녹음이 수십 MB 라 전부 RAM 에 올릴 수 없다.
SPOOL_MAX_BYTES = 5 * 1024 * 1024

# whisper-1 의 업로드 상한. 넘으면 whisper 가 400 을 내는데, 그러면 우리 쪽에서 502 로
# 뭉개져 원인이 안 보인다. 다운로드 직후 직접 재서 명확한 400 을 준다.
WHISPER_MAX_BYTES = 25 * 1024 * 1024

# whisper-1 이 받는 확장자. 백엔드가 올리는 회의 녹음은 .ogg(Opus) 다 — LiveKit Egress 가
# 그 형식으로 뽑는다.
SUPPORTED_EXTENSIONS = {".mp3", ".mp4", ".mpeg", ".mpga", ".m4a", ".ogg", ".wav", ".webm"}

# URL 에서 확장자를 못 얻었을 때 Content-Type 으로 역추적한다.
CONTENT_TYPE_EXTENSIONS = {
    "audio/mpeg": ".mp3",
    "audio/mp3": ".mp3",
    "audio/mp4": ".m4a",
    "audio/m4a": ".m4a",
    "audio/x-m4a": ".m4a",
    "audio/wav": ".wav",
    "audio/x-wav": ".wav",
    "audio/wave": ".wav",
    "audio/webm": ".webm",
    "audio/ogg": ".ogg",
    "video/mp4": ".mp4",
    "video/webm": ".webm",
}


def _extension_from_url(audio_url: str) -> Optional[str]:
    """URL 경로의 확장자. 쿼리스트링(서명 파라미터)은 urlparse 가 이미 떼어낸다."""
    path = unquote(urlparse(audio_url).path)
    extension = os.path.splitext(path)[1].lower()
    return extension if extension in SUPPORTED_EXTENSIONS else None


def _extension_from_content_type(content_type: str) -> Optional[str]:
    # "audio/mpeg; charset=binary" 처럼 파라미터가 붙어 올 수 있다.
    base = (content_type or "").split(";")[0].strip().lower()
    return CONTENT_TYPE_EXTENSIONS.get(base)


async def _download_audio(audio_url: str) -> Tuple[str, IO[bytes]]:
    """
    서명된 URL 에서 오디오를 내려받아 (whisper 에 넘길 파일이름, 파일객체) 를 돌려준다.

    파일이름에 확장자가 반드시 있어야 한다 — OpenAI 는 확장자로 포맷을 판별한다.
    호출자는 다 쓴 뒤 파일객체를 close() 해야 한다.
    """
    scheme = urlparse(audio_url).scheme.lower()
    if scheme not in ("http", "https"):
        # httpx 가 어차피 못 여는 스킴이지만, 여기서 막아야 502 가 아니라 400 이 된다.
        raise HTTPException(status_code=400, detail="audioUrl 은 http/https URL 이어야 합니다.")

    extension = None
    spooled = tempfile.SpooledTemporaryFile(max_size=SPOOL_MAX_BYTES)
    try:
        async with httpx.AsyncClient(
            timeout=DOWNLOAD_TIMEOUT_SECONDS, follow_redirects=True
        ) as http:
            async with http.stream("GET", audio_url) as resp:
                if resp.status_code != 200:
                    # 서명 만료(403)나 오타(404)가 여기 걸린다. URL 에 서명이 붙어 있어
                    # 로그에는 남기지 않는다.
                    logger.warning("오디오 다운로드 실패 status=%s", resp.status_code)
                    raise HTTPException(
                        status_code=502, detail="녹음 파일을 내려받지 못했습니다."
                    )

                extension = _extension_from_url(audio_url) or _extension_from_content_type(
                    resp.headers.get("content-type", "")
                )

                async for chunk in resp.aiter_bytes():
                    spooled.write(chunk)

        size = spooled.tell()
        if size == 0:
            raise HTTPException(status_code=502, detail="내려받은 녹음 파일이 비어 있습니다.")
        if size > WHISPER_MAX_BYTES:
            raise HTTPException(
                status_code=400,
                detail=f"녹음 파일이 너무 큽니다 ({size:,} bytes). whisper-1 은 "
                f"{WHISPER_MAX_BYTES:,} bytes({WHISPER_MAX_BYTES // (1024 * 1024)}MB) 까지만 받습니다.",
            )
        if extension is None:
            raise HTTPException(
                status_code=400,
                detail="오디오 형식을 알 수 없습니다. audioUrl 에 확장자"
                "(.mp3/.mp4/.mpeg/.mpga/.m4a/.ogg/.wav/.webm)를 포함해 주세요.",
            )
    except HTTPException:
        spooled.close()
        raise
    except Exception:
        spooled.close()
        logger.exception("오디오 다운로드 오류")
        raise HTTPException(status_code=502, detail="녹음 파일을 내려받지 못했습니다.")

    spooled.seek(0)
    return f"audio{extension}", spooled


def _to_utterances(result: dict) -> List[Utterance]:
    """whisper verbose_json 의 segments 를 발화 배열로 옮긴다."""
    segments = result.get("segments") or []

    utterances = []
    for segment in segments:
        # segments[].text 는 앞에 공백이 하나 붙어 온다.
        text = (segment.get("text") or "").strip()
        if not text:
            continue
        utterances.append(
            Utterance(
                startSeconds=round(float(segment.get("start") or 0.0), 2),
                endSeconds=round(float(segment.get("end") or 0.0), 2),
                text=text,
            )
        )

    if utterances:
        return utterances

    # segments 가 없는데 text 는 있는 경우(짧은 녹음에서 관측될 수 있다).
    # 통째로 한 구간에 담아 응답이 빈 배열로 나가는 것을 막는다.
    whole = (result.get("text") or "").strip()
    if whole:
        return [
            Utterance(
                startSeconds=0.0,
                endSeconds=round(float(result.get("duration") or 0.0), 2),
                text=whole,
            )
        ]
    return []


async def transcribe_session_audio(data: SessionTranscribeRequest) -> SessionTranscribeResponse:
    """세션 녹음 URL 을 받아 구간 타임스탬프가 붙은 발화 배열로 변환한다."""
    filename, audio = await _download_audio(data.audioUrl)
    try:
        result = await client.transcribe_audio(
            filename=filename, content=audio, language=data.language
        )
    finally:
        audio.close()

    return SessionTranscribeResponse(utterances=_to_utterances(result))
