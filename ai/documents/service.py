"""
프로젝트 서류 추천 / 생성 / 갱신 제안 (gpt-5).

- template-recommend : 프로젝트 개요만 보고 만들 서류를 고른다 (DB 미접근)
- generate           : 서류 한 건을 만든다 (DB 미접근)
- revision-document  : 제목만 보고 고칠 문서를 추린다 (nano, DB 미접근)
- revision-suggest   : 회의 결정을 반영해 문서 1건에서 고칠 줄을 찾는다 (DB 미접근)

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
    revision_document,
    revision_suggest,
    template_recommend,
)
from documents.schemas import (
    DocumentGenerateRequest,
    DocumentRevisionSuggestRequest,
    DocumentTemplateRecommendRequest,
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


async def select_revision_documents(data: RevisionDocumentRequest) -> dict:
    """
    최종 회의록과 문서 **제목 목록**만 보고 고쳐야 할 문서를 추린다. (nano)

    본문도 DB 도 보지 않는다 — 요청 본문만으로 완결된다. 본문을 전부 읽는
    revision-suggest(gpt-5) 앞단에서 대상을 줄이는 용도라 가벼운 모델을 쓴다.
    """
    print(f"🗂️ [갱신 대상 문서 선별(nano) 시작] 후보 {len(data.documentTitles)}건")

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
    줄 안의 공백 개수를 바꿔 오는 일이 잦아 공백을 접어서 비교한다. (_locate_line 과 같은 이유)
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
    회의 결정을 반영해 문서 1건에서 고쳐야 할 줄을 찾는다.

    DB 를 보지 않는다 — 제목·본문·회의록을 요청으로 받아 그것만 읽는다. 여러 문서가
    필요하면 백엔드가 이 API 를 병렬로 부른다. 실제 수정·저장은 하지 않는다.

    줄 번호는 LLM 이 센 값이 아니다. LLM 이 인용한 원문을 본문에서 찾아 역산하고,
    유일하게 찾지 못한 제안은 버린다.
    """
    print(f"🔎 [문서 갱신 제안(gpt-5) 시작] {data.title} ({len(data.content)}자)")

    if len(data.content) > revision_suggest.MAX_DOC_CHARS:
        # 프롬프트에는 앞부분만 들어간다. 응답이 줄 단위라 잘린 뒷부분은 "제안이 없는" 상태가
        # 될 뿐 사라지지는 않지만, 그 구간을 검토하지 않았다는 사실은 남겨 둔다.
        logger.warning(
            "본문이 %d자라 앞 %d자만 검토함: %s",
            len(data.content), revision_suggest.MAX_DOC_CHARS, data.title,
        )

    async with _generate_semaphore:
        raw = await call_summary_model(
            revision_suggest.DEVELOPER_PROMPT,
            revision_suggest.build(data.title, data.content, data.meetingNote),
            json_mode=True,
        )

    try:
        parsed = parse_json_object(raw)
    except (json.JSONDecodeError, TypeError, ValueError, IndexError):
        logger.error("갱신 제안 JSON 파싱 실패 (%s): %r", data.title, (raw or "")[:500])
        raise HTTPException(status_code=502, detail="AI 갱신 제안 결과를 해석하지 못했습니다.")

    revisions = _clean_revisions(parsed.get("revisions"), data.content)
    print(f"✅ [문서 갱신 제안 완료] {data.title} · 제안 {len(revisions)}개")
    return {"title": data.title, "revisions": revisions}


def _locate_line(content: str, quote: str):
    """
    인용(quote)이 본문의 몇 번째 줄인지 찾는다.
    정확히 한 줄에서만 찾을 때 (줄번호 1-based, 그 줄 전체)를 돌려주고, 0줄이거나
    2줄 이상이면 None 이다.

    LLM 이 인용을 옮기면서 앞뒤 공백이나 줄 안의 공백 개수가 달라지는 일이 잦아, 공백을
    하나로 접어서 비교한다. 줄 전체가 일치하는 경우를 먼저 보고, 없으면 그 줄의 일부로
    포함되는 경우를 본다.
    """
    norm_quote = " ".join(quote.split())
    if not norm_quote:
        return None

    lines = content.splitlines()
    exact = []
    partial = []
    for i, line in enumerate(lines, start=1):
        norm_line = " ".join(line.split())
        if not norm_line:
            continue
        if norm_line == norm_quote:
            exact.append((i, line))
        elif norm_quote in norm_line:
            partial.append((i, line))

    if len(exact) == 1:
        return exact[0]
    if not exact and len(partial) == 1:
        # 줄의 일부만 인용한 경우. 줄 번호는 특정되므로 받아들이되, content 는 줄 전체를
        # 대체하는 값으로 해석된다는 점이 프롬프트 지시와 어긋날 수 있어 기록해 둔다.
        logger.info("인용이 줄의 일부라 줄 전체를 대상으로 잡음: %r", norm_quote[:60])
        return partial[0]
    return None


def _clean_revisions(items, content: str) -> list:
    """
    LLM 이 준 제안 배열을 정리한다.

    인용한 줄을 본문에서 유일하게 찾을 수 있는 것만 남긴다. 이 검증이 없으면 존재하지 않는
    줄을 가리키는 제안이 그대로 올라간다. 줄 번호는 여기서 역산한 값이고, LLM 이 센 값은
    쓰지 않는다.
    """
    if not isinstance(items, list):
        return []

    cleaned = []
    seen_lines = set()
    for item in items:
        if not isinstance(item, dict):
            continue

        quote = str(item.get("quote") or "")
        if not quote.strip():
            logger.warning("인용이 비어 제외: %r", item.get("description"))
            continue

        # 응답 계약이 줄 하나(anchorLine)이므로 여러 줄에 걸친 인용은 받을 수 없다.
        if "\n" in quote or "\r" in quote:
            logger.warning("인용이 여러 줄에 걸쳐 제외: %r", quote[:60])
            continue

        located = _locate_line(content, quote)
        if located is None:
            logger.warning("인용한 줄을 본문에서 유일하게 찾지 못해 제외: %r", quote[:80])
            continue

        line_no, _line_text = located
        # 한 줄에 두 제안이 오면 둘 다 줄 전체를 교체하려 해 충돌한다. 먼저 온 것만 남긴다.
        if line_no in seen_lines:
            logger.warning("같은 줄(%d)에 제안이 중복돼 제외: %r", line_no, quote[:60])
            continue

        new_content = str(item.get("content") or "").strip()
        if not new_content:
            logger.warning("고친 문구가 비어 제외 (line %d): %r", line_no, quote[:60])
            continue

        seen_lines.add(line_no)
        cleaned.append({
            "anchorLine": line_no,
            "description": str(item.get("description") or "").strip(),
            "content": new_content,
        })

        if len(cleaned) >= revision_suggest.MAX_REVISIONS:
            break

    # 줄 번호 순으로 보여주는 편이 읽기 쉽고, 백엔드가 역순으로 적용하기도 편하다.
    cleaned.sort(key=lambda r: r["anchorLine"])
    return cleaned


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
