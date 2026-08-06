"""
프로젝트 연혁 항목 생성.

DB 를 보지 않는다. 요청 본문만으로 완결되고, 무엇이 한 구간인지도 백엔드가 정한다.

**LLM 응답을 그대로 백엔드에 흘려보내지 않는다.** 걸러야 하는 지점이 셋이다.
  1. `changedDocs` 는 요청에 없던 문서를 지어낼 수 있다 → 요청 목록의 부분집합으로 좁힌다.
  2. `forecasts` 는 근거 없이 만들어질 수 있다 → `reason` 이 빈 제안은 버린다.
     근거 없는 제안은 예측이 되고, 예측은 틀리면 이 기능의 신뢰를 통째로 깎는다.
  3. `verdict` 는 규정 밖 값이 올 수 있다 → 모르는 값은 `NOT_MENTIONED` 로 본다.
     "판정 불가" 로 두는 편이 "안 했다" 로 단정하는 것보다 안전하다.
"""
import asyncio
import json
import logging
from typing import Any, Dict, List

from fastapi import HTTPException

from llm.client import call_summary_model, parse_json_object
from projects.prompts import timeline_entry
from projects.schemas import TimelineEntryRequest

logger = logging.getLogger("projects.service")

# GMS 로 나가는 무거운(gpt-5) 호출의 동시 상한. 주간 배치가 프로젝트마다 한 번씩 나가므로
# 프로젝트가 늘면 한꺼번에 몰린다. 요청마다가 아니라 프로세스 전체에서 하나를 공유해야 의미가 있다.
_entry_semaphore = asyncio.Semaphore(3)

# 백엔드의 headline 컬럼 길이. 넘겨 보내면 저장이 DB 제약 위반으로 터진다.
# 프롬프트는 25자를 요구하지만 지키지 않을 때가 있어 여기서 한 번 더 막는다.
_HEADLINE_MAX_LENGTH = 100

_VERDICTS = {"DONE", "NOT_DONE", "NOT_MENTIONED"}
_HORIZONS = {"NEXT", "AFTER_NEXT"}


async def create_timeline_entry(data: TimelineEntryRequest) -> dict:
    print(f"📅 [연혁 항목 생성(gpt-5) 시작] {data.periodLabel} 회의 {len(data.meetingNotes)}건")

    async with _entry_semaphore:
        raw = await call_summary_model(
            timeline_entry.DEVELOPER_PROMPT,
            timeline_entry.build(data),
            json_mode=True,
        )

    try:
        parsed = parse_json_object(raw)
    except (json.JSONDecodeError, TypeError, ValueError, IndexError):
        logger.error("연혁 항목 JSON 파싱 실패: %r", (raw or "")[:500])
        raise HTTPException(status_code=502, detail="연혁 항목을 생성하지 못했습니다.")

    headline = _text(parsed.get("headline"))[:_HEADLINE_MAX_LENGTH]
    if not headline:
        # 머리말은 연혁 카드의 본체다. 이게 비면 항목을 저장할 값어치가 없으니 실패로 돌린다.
        logger.error("연혁 항목에 headline 이 없음: %r", (raw or "")[:500])
        raise HTTPException(status_code=502, detail="연혁 항목을 생성하지 못했습니다.")

    entry = {
        "headline": headline,
        "decisions": _pairs(parsed.get("decisions"), "statement", "rationale"),
        "changedDocs": _changed_docs(parsed.get("changedDocs"), data.appliedDocuments),
        "openIssues": _pairs(parsed.get("openIssues"), "statement", "reason"),
        "resolved": _pairs(parsed.get("resolved"), "statement", "evidence"),
        "forecasts": _forecasts(parsed.get("forecasts")),
        "forecastReview": _forecast_review(parsed.get("forecastReview")),
    }
    print(f"✅ [연혁 항목 완료] {headline} "
          f"(결정 {len(entry['decisions'])} · 미결 {len(entry['openIssues'])} "
          f"· 제안 {len(entry['forecasts'])})")
    return entry


def _changed_docs(value: Any, applied: List[str]) -> List[dict]:
    """
    요청에 있던 문서만 남긴다. 공백만 다른 표기는 요청에 적힌 쪽으로 되돌리고, 같은 문서가
    두 번 나오면 한 번만 남긴다 — 백엔드가 제목으로 문서를 찾으므로 표기가 어긋나면 못 찾는다.
    """
    known = {_normalize(title): title for title in applied}
    picked: List[dict] = []
    seen = set()
    for item in _objects(value):
        key = _normalize(_text(item.get("title")))
        if key not in known or key in seen:
            continue
        seen.add(key)
        picked.append({"title": known[key], "summary": _text(item.get("summary"))})
    return picked


def _forecasts(value: Any) -> List[dict]:
    """근거 없는 제안은 버린다. `reason` 이 비었다면 그건 제안이 아니라 예측이다."""
    forecasts = []
    for item in _objects(value):
        statement = _text(item.get("statement"))
        reason = _text(item.get("reason"))
        if not statement or not reason:
            continue
        horizon = _text(item.get("horizon")).upper()
        if horizon not in _HORIZONS:
            continue
        # 확신도가 비거나 이상하면 낮은 쪽으로 본다 — 없는 확신을 만들어 주지 않는다.
        confidence = _text(item.get("confidence")).upper()
        forecasts.append({
            "horizon": horizon,
            "statement": statement,
            "reason": reason,
            "confidence": "HIGH" if confidence == "HIGH" else "LOW",
        })
    return forecasts


def _forecast_review(value: Any) -> List[dict]:
    review = []
    for item in _objects(value):
        statement = _text(item.get("statement"))
        if not statement:
            continue
        verdict = _text(item.get("verdict")).upper()
        review.append({
            "statement": statement,
            # 모르는 값을 NOT_DONE 으로 떨어뜨리면 팀을 과소평가한다. 판정 불가가 안전한 기본값이다.
            "verdict": verdict if verdict in _VERDICTS else "NOT_MENTIONED",
            "evidence": _text(item.get("evidence")),
        })
    return review


def _pairs(value: Any, key: str, detail_key: str) -> List[dict]:
    """`statement` 가 빈 항목은 화면에 빈 줄로 나가므로 뺀다. 순서는 모델이 준 대로 둔다 —
    그 순서가 곧 중요도라, 다시 정렬하면 화면 접기가 엉뚱한 것을 위에 올린다."""
    items = []
    for item in _objects(value):
        statement = _text(item.get(key))
        if statement:
            items.append({key: statement, detail_key: _text(item.get(detail_key))})
    return items


def _objects(value: Any) -> List[Dict[str, Any]]:
    """배열이 아니거나 원소가 객체가 아닌 응답에도 죽지 않는다."""
    if not isinstance(value, list):
        return []
    return [item for item in value if isinstance(item, dict)]


def _text(value: Any) -> str:
    return value.strip() if isinstance(value, str) else ""


def _normalize(title: str) -> str:
    return " ".join(title.split())
