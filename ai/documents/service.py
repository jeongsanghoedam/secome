"""
프로젝트 서류 추천 / 생성 (gpt-5, RAG 미사용).

프로젝트 생성 시점 기능이라 참고할 기존 문서가 아직 없다.
프롬프트 문구는 documents/prompts/ 에 있다. 여기서는 흐름(검증 → 호출 → 후처리)만 다룬다.
"""
import asyncio
import json
import logging

from fastapi import HTTPException

from documents.catalog import resolve_catalog_title, resolve_title
from documents.prompts import document_generate, template_recommend
from documents.schemas import DocumentGenerateRequest, DocumentTemplateRecommendRequest
from llm.client import call_summary_model, parse_json_object

logger = logging.getLogger("documents.service")

# 서류 생성은 백엔드가 서류 수만큼 동시에 부른다. GMS 로 나가는 동시 호출을 제한하려면
# 요청마다가 아니라 프로세스 전체에서 하나를 공유해야 한다.
# (Python 3.10+ 의 Semaphore 는 생성 시점에 이벤트 루프를 잡지 않아 모듈 레벨 생성이 안전하다)
# 주의: uvicorn --workers 를 쓰면 프로세스마다 생겨 상한이 곱해진다.
GENERATE_CONCURRENCY = 5
_generate_semaphore = asyncio.Semaphore(GENERATE_CONCURRENCY)


async def generate_document(data: DocumentGenerateRequest) -> dict:
    """
    서류 한 건을 만든다.

    여러 건이 필요하면 백엔드가 이 API 를 병렬로 여러 번 부른다. 한 요청에 여러 서류를
    담지 않는 이유는 두 가지다 — 모델이 한 응답 안에서 분량을 배분해 뒤쪽 서류가
    목차만 남은 껍데기가 되고, 요청 하나가 수 분씩 걸려 타임아웃에 걸린다.
    """
    title = resolve_title(data.title)
    if not title:
        raise HTTPException(status_code=422, detail="서류 제목이 비어 있습니다.")

    print(f"📝 [서류 생성(gpt-5) 시작] {title}")

    # 백엔드가 동시에 몇 건을 쏘든 GMS 로 나가는 동시 호출은 여기서 묶어 제한한다.
    async with _generate_semaphore:
        content = await call_summary_model(
            document_generate.DEVELOPER_PROMPT,
            document_generate.build(data, title),
        )

    if not content.strip():
        logger.error("서류 생성 결과가 비어 있음: %s", title)
        raise HTTPException(status_code=502, detail="AI 가 서류 내용을 생성하지 못했습니다.")

    print(f"✅ [서류 생성 완료] {title} ({len(content)}자)")
    return {"title": title, "content": content}


async def recommend_templates(data: DocumentTemplateRecommendRequest) -> dict:
    """프로젝트 개요(이름/설명/유형/팀 규모)만 보고 필요한 문서 템플릿을 추천한다."""
    print(f"📑 [맞춤형 템플릿 추천(gpt-5) 시작] 프로젝트: {data.projectName}")

    raw = await call_summary_model(
        template_recommend.DEVELOPER_PROMPT,
        template_recommend.build(data),
        json_mode=True,
    )

    try:
        parsed = parse_json_object(raw)
    except (json.JSONDecodeError, TypeError, ValueError, IndexError):
        logger.error("템플릿 추천 JSON 파싱 실패: %r", (raw or "")[:500])
        raise HTTPException(status_code=502, detail="AI 템플릿 추천 결과를 해석하지 못했습니다.")

    recommended = _clean_template_list(parsed.get("recommendedTemplates"))
    # 모델이 양쪽에 같은 문서를 넣는 경우가 있어 추가 목록에서 걷어낸다.
    # 제목은 이미 카탈로그 표기로 통일돼 있어 그대로 비교하면 된다.
    seen = {t["title"] for t in recommended}
    additional = [
        t for t in _clean_template_list(parsed.get("additionalTemplates"))
        if t["title"] not in seen
    ]

    print(f"✅ [맞춤형 템플릿 추천 완료] 추천 {len(recommended)}개 / 추가 {len(additional)}개")
    return {"recommendedTemplates": recommended, "additionalTemplates": additional}


def _clean_template_list(items) -> list:
    """
    LLM이 준 템플릿 배열을 정리한다.
    카탈로그에 없는 제목은 버리고, 있는 제목은 카탈로그의 표기로 통일한다.
    """
    if not isinstance(items, list):
        return []

    cleaned = []
    seen = set()
    for item in items:
        if not isinstance(item, dict):
            continue

        canonical = resolve_catalog_title(item.get("title"))
        if canonical is None:
            logger.warning("카탈로그에 없는 템플릿 제목이라 제외: %r", item.get("title"))
            continue
        if canonical in seen:
            continue

        seen.add(canonical)
        cleaned.append({"title": canonical, "description": str(item.get("description") or "").strip()})
    return cleaned
