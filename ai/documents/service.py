"""
프로젝트 서류 추천 / 생성 / 갱신 제안 (gpt-5).

- template-recommend : 프로젝트 인터뷰 문답만 보고 만들 서류를 고른다 (DB 미접근)
- generate           : 서류 한 건을 만든다 (DB 미접근)
- revision-document  : 제목만 보고 고칠 문서를 추린다 (mini, DB 미접근)
- revision-suggest   : 회의 결정을 반영해 문서 1건을 고쳐 전문으로 돌려준다 (DB 미접근)

**네 엔드포인트 모두 DB 를 보지 않는다.** 필요한 자료는 전부 요청 본문으로 받는다.

프롬프트 문구는 documents/prompts/ 에 있다. 여기서는 흐름(검증 → 호출 → 후처리)만 다룬다.
"""
import asyncio
import json
import logging

from fastapi import HTTPException

from documents.catalog import resolve_catalog_title, resolve_title
from documents.prompts import (
    document_generate,
    question_recommend,
    revision_document,
    revision_suggest,
    template_recommend,
)
from documents.schemas import (
    DocumentGenerateRequest,
    DocumentRevisionSuggestRequest,
    DocumentTemplateRecommendRequest,
    QuestionRecommendRequest,
    RevisionDocumentRequest,
)
from llm.client import call_chat_model, call_summary_model, parse_json_object

logger = logging.getLogger("documents.service")

# GMS 로 나가는 무거운(gpt-5) 문서 작업의 동시 호출 상한. 요청마다가 아니라 프로세스
# 전체에서 하나를 공유해야 의미가 있다.
# (Python 3.10+ 의 Semaphore 는 생성 시점에 이벤트 루프를 잡지 않아 모듈 레벨 생성이 안전하다)
# 주의: uvicorn --workers 를 쓰면 프로세스마다 생겨 상한이 곱해진다.
#
# generate 와 revision-suggest 는 둘 다 백엔드가 서류 수만큼 동시에 부른다. 같은 게이트를
# 쓰므로 두 기능이 함께 몰려도 GMS 로는 5건까지만 나간다.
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
    """프로젝트 이름·설명과 인터뷰 질문·답변을 보고 필요한 문서 템플릿을 추천한다."""
    print(f"📑 [맞춤형 템플릿 추천(gpt-5) 시작] {data.projectName} (인터뷰 문답 {len(data.questions)}건)")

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


async def recommend_questions(data: QuestionRecommendRequest) -> dict:
    """
    프로젝트 이름·설명과 기존 인터뷰 문답을 보고 새 인터뷰 질문을 최대 5개 만든다. (mini)

    인터뷰 진행 중에 부르는 API 라 가벼운 모델을 쓴다. 기존 질문과 겹치거나
    빈 질문은 여기서 걸러내므로, 응답 questions 는 요청에 없던 질문만 담는다.
    """
    print(f"❓ [인터뷰 질문 추천(mini) 시작] {data.projectName} (기존 문답 {len(data.questions)}건)")

    raw = await call_chat_model(
        question_recommend.DEVELOPER_PROMPT,
        question_recommend.build(data),
        json_mode=True,
    )

    try:
        parsed = parse_json_object(raw)
    except (json.JSONDecodeError, TypeError, ValueError, IndexError):
        logger.error("질문 추천 JSON 파싱 실패: %r", (raw or "")[:500])
        raise HTTPException(status_code=502, detail="AI 질문 추천 결과를 해석하지 못했습니다.")

    items = parsed.get("questions")
    existing = {" ".join(qa.question.split()) for qa in data.questions}
    picked = []
    seen = set()
    for item in items if isinstance(items, list) else []:
        if not isinstance(item, str):
            continue
        text = item.strip()
        key = " ".join(text.split())
        if not text or key in seen or key in existing:
            continue
        seen.add(key)
        picked.append(text)
        if len(picked) >= question_recommend.MAX_QUESTIONS:
            break

    print(f"✅ [인터뷰 질문 추천 완료] {len(picked)}개")
    return {"questions": [{"recommendQuestion": q} for q in picked]}


async def select_revision_documents(data: RevisionDocumentRequest) -> dict:
    """
    최종 회의록과 문서 **제목 목록**만 보고 고쳐야 할 문서를 추린다. (mini)

    본문도 DB 도 보지 않는다 — 요청 본문만으로 완결된다. 본문을 전부 읽는
    revision-suggest(gpt-5) 앞단에서 대상을 줄이는 용도라 가벼운 모델을 쓴다.
    """
    print(f"🗂️ [갱신 대상 문서 선별(mini) 시작] 후보 {len(data.documentTitles)}건")

    raw = await call_chat_model(
        revision_document.DEVELOPER_PROMPT,
        revision_document.build(data.meetingNote, data.documentTitles),
        json_mode=True,
    )

    try:
        parsed = parse_json_object(raw)
    except (json.JSONDecodeError, TypeError, ValueError, IndexError):
        logger.error("갱신 대상 선별 JSON 파싱 실패: %r", (raw or "")[:500])
        raise HTTPException(status_code=502, detail="AI 선별 결과를 해석하지 못했습니다.")

    titles = _pick_known_titles(parsed.get("titles"), data.documentTitles)
    print(f"✅ [갱신 대상 문서 선별 완료] {len(titles)}건")
    return {"titles": titles}


def _pick_known_titles(items, allowed: list[str]) -> list[str]:
    """
    LLM 이 고른 제목 중 요청에 실제로 있던 것만, 요청에 적힌 표기 그대로 남긴다.

    없는 제목을 지어내면 백엔드가 매칭에 실패하므로 여기서 막는다. 모델이 앞뒤 공백이나
    줄 안의 공백 개수를 바꿔 오는 일이 잦아 공백을 접어서 비교한다.
    """
    if not isinstance(items, list):
        return []

    lookup = {" ".join(t.split()): t for t in allowed}
    picked = []
    seen = set()
    for item in items:
        if not isinstance(item, str):
            continue
        canonical = lookup.get(" ".join(item.split()))
        if canonical is None:
            logger.warning("요청에 없던 제목이라 제외: %r", item[:80])
            continue
        if canonical in seen:
            continue
        seen.add(canonical)
        picked.append(canonical)
    return picked


async def suggest_revisions(data: DocumentRevisionSuggestRequest) -> dict:
    """
    회의 결정을 반영해 문서 1건을 고쳐 **전문**으로 돌려준다.

    DB 를 보지 않는다 — 제목·본문·회의록을 요청으로 받아 그것만 읽는다. 여러 문서가
    필요하면 백엔드가 이 API 를 병렬로 부른다. 저장은 백엔드 몫이다.
    """
    if len(data.content) > revision_suggest.MAX_DOC_CHARS:
        # 본문을 잘라 프롬프트에 넣으면 잘린 뒷부분이 응답(전문)에서 통째로 사라진다.
        # 조용히 날리느니 거절한다.
        raise HTTPException(
            status_code=422,
            detail=(
                f"문서 본문이 너무 깁니다. {revision_suggest.MAX_DOC_CHARS}자 이하여야 합니다 "
                f"(현재 {len(data.content)}자)."
            ),
        )

    print(f"🔎 [문서 갱신(gpt-5) 시작] {data.title} ({len(data.content)}자)")

    async with _generate_semaphore:
        revised = await call_summary_model(
            revision_suggest.DEVELOPER_PROMPT,
            revision_suggest.build(data.title, data.content, data.meetingNote),
        )

    revised = revised.strip()
    if not _looks_complete(revised, data.content):
        logger.error(
            "갱신 결과가 원문보다 크게 짧음 (%s): 원문 %d자 → 결과 %d자",
            data.title, len(data.content), len(revised),
        )
        raise HTTPException(status_code=502, detail="AI 가 문서 전문을 온전히 돌려주지 못했습니다.")

    print(f"✅ [문서 갱신 완료] {data.title} ({len(data.content)}자 → {len(revised)}자)")
    return {"title": data.title, "content": revised}


# 갱신 결과로 인정할 최소 길이 비율. 이 값을 밑돌면 모델이 문서를 요약했거나
# 고친 부분만 뽑아 보낸 것으로 본다.
MIN_REVISED_RATIO = 0.5


def _looks_complete(revised: str, original: str) -> bool:
    """
    갱신 결과가 원문을 통째로 다시 쓴 것처럼 보이는지 본다.

    응답이 전문이라 가장 위험한 실패는 틀리게 고치는 것이 아니라 **말없이 빠뜨리는 것**이다.
    모델이 "...(이하 동일)" 로 줄이거나 고친 부분만 뽑아 보내면 백엔드가 그대로 저장해
    문서 대부분이 사라진다. 길이는 조잡한 신호지만 그 사고만은 확실히 잡는다.
    """
    return bool(revised) and len(revised) >= len(original) * MIN_REVISED_RATIO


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
