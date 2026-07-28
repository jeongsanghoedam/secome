"""
프로젝트 서류 추천 / 생성 (gpt-5, RAG 미사용).

프로젝트 생성 시점 기능이라 참고할 기존 문서가 아직 없다.
"""
import asyncio
import json
import logging

from fastapi import HTTPException

from documents.catalog import (
    DOCUMENT_OUTLINES,
    DOCUMENT_TEMPLATE_CATALOG,
    PRE_MEETING_MINUTES_TITLE,
    resolve_catalog_title,
    resolve_sibling_titles,
    resolve_title,
)
from documents.schemas import DocumentGenerateRequest, DocumentTemplateRecommendRequest
from llm.client import call_summary_model, parse_json_object

logger = logging.getLogger("documents.service")

# 서류 생성은 백엔드가 서류 수만큼 동시에 부른다. GMS 로 나가는 동시 호출을 제한하려면
# 요청마다가 아니라 프로세스 전체에서 하나를 공유해야 한다.
# (Python 3.10+ 의 Semaphore 는 생성 시점에 이벤트 루프를 잡지 않아 모듈 레벨 생성이 안전하다)
# 주의: uvicorn --workers 를 쓰면 프로세스마다 생겨 상한이 곱해진다.
GENERATE_CONCURRENCY = 5
_generate_semaphore = asyncio.Semaphore(GENERATE_CONCURRENCY)

DEVELOPER_PROMPT = (
    "You are a helpful AI assistant for the 'Secome' project management tool. "
    "Answer in Korean. Please provide the output in markdown format."
)
RECOMMEND_DEVELOPER_PROMPT = (
    "You are a helpful AI assistant for the 'Secome' project management tool. "
    "Answer in Korean. Respond with a single JSON object and nothing else."
)


# ---------------------------------------------------------
# 서류 생성
# ---------------------------------------------------------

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
        content = await call_summary_model(DEVELOPER_PROMPT, _build_prompt(data, title))

    if not content.strip():
        logger.error("서류 생성 결과가 비어 있음: %s", title)
        raise HTTPException(status_code=502, detail="AI 가 서류 내용을 생성하지 못했습니다.")

    print(f"✅ [서류 생성 완료] {title} ({len(content)}자)")
    return {"title": title, "content": content}


def _build_prompt(data: DocumentGenerateRequest, title: str) -> str:
    """서류 한 건의 프롬프트를 만든다. 아는 서류면 전용 목차를, 아니면 목차부터 세우게 한다."""
    prompt = "[프로젝트 정보]\n"
    prompt += f"- 이름: {data.projectName}\n"
    if data.projectDescription:
        prompt += f"- 설명: {data.projectDescription}\n"
    if data.projectType:
        prompt += f"- 유형: {data.projectType}\n"
    if data.teamSize is not None:
        prompt += f"- 팀 규모: {data.teamSize}명\n"

    if title == PRE_MEETING_MINUTES_TITLE:
        intro = "참석자들이 첫 회의 전에 읽고 준비할 수 있는 '사전 회의록(가이드)'"
    else:
        intro = f"'{title}'"

    prompt += f"\n위 정보를 바탕으로 {intro} 문서를 마크다운으로 작성해 줘.\n"
    if data.description:
        prompt += f"이 문서에 담기로 한 내용: {data.description}\n"

    # 아는 서류면 큐레이션된 목차를 주고, 유저가 직접 적은 제목이면 목차를 스스로 세우게 한다.
    outline = DOCUMENT_OUTLINES.get(title)
    if outline:
        prompt += f"\n[포함할 항목]\n{outline}\n"
    else:
        prompt += (
            f"\n[목차]\n'{title}' 라는 이름의 문서라면 일반적으로 어떤 항목이 들어가는지 "
            "먼저 스스로 정한 뒤 그 목차대로 작성할 것. "
            "이 프로젝트에서 그 문서가 실제로 쓰이려면 무엇이 적혀 있어야 하는지를 기준으로 판단할 것.\n"
        )

    peers = resolve_sibling_titles(data.siblingTitles, title)
    if peers:
        prompt += (
            f"\n[함께 만들어지는 다른 서류]\n{', '.join(peers)}\n"
            "위 서류들이 맡을 내용까지 끌어와 쓰지 말고, 이 문서의 범위에만 집중할 것. "
            "다만 프로젝트 이름·기능 명칭·용어는 다른 서류와 어긋나지 않게 프로젝트 설명 그대로 쓸 것.\n"
        )

    prompt += (
        "\n규칙:\n"
        "- 이 프로젝트에 맞는 구체적인 내용으로 채울 것. 'TBD'나 '(내용 입력)' 같은 빈칸을 남기지 말 것.\n"
        "- 표로 정리하는 게 나은 항목은 마크다운 표를 쓸 것.\n"
        f"- 문서 최상단에 '# {title}' 제목을 넣을 것.\n"
    )
    return prompt


# ---------------------------------------------------------
# 맞춤형 템플릿 추천
# ---------------------------------------------------------

async def recommend_templates(data: DocumentTemplateRecommendRequest) -> dict:
    """프로젝트 개요(이름/설명/유형/팀 규모)만 보고 필요한 문서 템플릿을 추천한다."""
    print(f"📑 [맞춤형 템플릿 추천(gpt-5) 시작] 프로젝트: {data.projectName}")

    raw = await call_summary_model(RECOMMEND_DEVELOPER_PROMPT, _build_recommend_prompt(data), json_mode=True)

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


def _build_recommend_prompt(data: DocumentTemplateRecommendRequest) -> str:
    prompt = "다음 프로젝트를 이제 막 시작하는 팀이 어떤 문서를 만들어야 할지 추천해 줘.\n\n"
    prompt += f"- 프로젝트 이름: {data.projectName}\n"
    if data.projectDescription:
        prompt += f"- 프로젝트 설명: {data.projectDescription}\n"
    if data.projectType:
        prompt += f"- 프로젝트 유형: {data.projectType}\n"
    if data.teamSize is not None:
        prompt += f"- 팀 규모: {data.teamSize}명\n"

    catalog = "\n".join(f"- {name}" for name in DOCUMENT_TEMPLATE_CATALOG)
    prompt += (
        f"\n고를 수 있는 문서는 아래 목록뿐이다.\n{catalog}\n\n"
        "이 중에서 두 그룹으로 나눠 고를 것.\n"
        "1) recommendedTemplates: 이 프로젝트라면 반드시 만들어야 하는 핵심 문서 3~5개.\n"
        "2) additionalTemplates: 필수는 아니지만 추가하면 좋은 문서 3~5개.\n\n"
        "규칙:\n"
        "- title은 위 목록의 이름을 한 글자도 바꾸지 말고 그대로 쓸 것. "
        "목록에 없는 문서는 절대 만들어내지 말 것.\n"
        "- 같은 문서를 두 그룹에 중복해서 넣지 말 것.\n"
        "- description은 '이 프로젝트에서 이 문서에 무엇을 적어야 하는지'를 "
        "프로젝트 설명·유형·팀 규모에 맞춰 구체적으로 쓰되, "
        "반드시 한 문장, 공백 포함 60자 이내로 끊을 것. 일반론을 쓰지 말 것.\n"
        "- 어떤 문서를 고를지는 프로젝트에 맞게 판단할 것. "
        "(팀이 작으면 문서를 줄이고, 크거나 복잡하면 협업용 문서를 더할 것)\n\n"
        "아래 JSON 형식으로만 답할 것:\n"
        '{"recommendedTemplates": [{"title": "...", "description": "..."}], '
        '"additionalTemplates": [{"title": "...", "description": "..."}]}\n'
    )
    return prompt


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
