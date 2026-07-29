"""
프로젝트 서류 추천 / 생성 / 갱신 제안 (gpt-5).

- template-recommend : 프로젝트 개요만 보고 만들 서류를 고른다 (RAG 미사용)
- generate           : 서류 한 건을 만든다 (RAG 미사용)
- revision-suggest   : 회의 결정을 반영해 기존 문서에서 고칠 곳을 찾는다 (DB 직접 조회)

프롬프트 문구는 documents/prompts/ 에 있다. 여기서는 흐름(검증 → 호출 → 후처리)만 다룬다.
"""
import asyncio
import json
import logging

from fastapi import HTTPException

from core import database
from documents.catalog import resolve_catalog_title, resolve_title
from documents.prompts import document_generate, revision_suggest, template_recommend
from documents.schemas import (
    DocumentGenerateRequest,
    DocumentRevisionSuggestRequest,
    DocumentTemplateRecommendRequest,
)
from llm.client import call_summary_model, parse_json_object
from rag import queries

logger = logging.getLogger("documents.service")

# GMS 로 나가는 무거운(gpt-5) 문서 작업의 동시 호출 상한. 요청마다가 아니라 프로세스
# 전체에서 하나를 공유해야 의미가 있다.
# (Python 3.10+ 의 Semaphore 는 생성 시점에 이벤트 루프를 잡지 않아 모듈 레벨 생성이 안전하다)
# 주의: uvicorn --workers 를 쓰면 프로세스마다 생겨 상한이 곱해진다.
#
# generate 는 백엔드가 서류 수만큼 동시에 부르고, revision-suggest 는 한 요청이 문서 수만큼
# 팬아웃한다. 둘이 같은 게이트를 쓰므로 동시에 몰려도 GMS 로는 5건까지만 나간다.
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


async def suggest_revisions(data: DocumentRevisionSuggestRequest) -> dict:
    """
    회의 결정을 반영해 프로젝트 문서에서 고쳐야 할 줄을 찾는다.

    백엔드는 요청자·프로젝트·STT 만 준다. 근거가 되는 최종 회의록과 검토 대상 문서 본문은
    AI 서버가 DB 에서 직접 읽는다.

    문서 1건당 gpt-5 호출 1회. 문서 수만큼 팬아웃하되 _generate_semaphore 로 묶는다.
    한 문서가 실패해도 전체를 실패시키지 않고 그 문서만 건너뛴다.

    반환은 {"revisions": [...]} 다. 문서별로 나누지 않고 한 배열에 모으며, 각 항목이
    documentId 를 들고 있다. 실제 수정·저장은 하지 않는다.
    """
    async with database.get_db_connection() as conn:
        if not await queries.is_project_member(conn, data.memberId, data.projectId):
            # rag/retrieval.py 는 AuthorizationError 를 그대로 올려 500 이 되지만,
            # 여기서는 처음부터 403 으로 내려준다.
            logger.warning(
                "문서 갱신 제안 인가 거부: member=%s project=%s", data.memberId, data.projectId
            )
            raise HTTPException(status_code=403, detail="해당 프로젝트에 접근할 권한이 없습니다.")

        note_row = await queries.fetch_latest_meeting_note(conn, data.projectId)
        if note_row is None or not (note_row["content"] or "").strip():
            raise HTTPException(
                status_code=404, detail="이 프로젝트에는 최종 회의록이 없습니다."
            )

        rows = await queries.fetch_revisable_documents(conn, data.projectId)

    # 본문이 빈 문서는 고칠 줄이 없으니 애초에 호출하지 않는다.
    targets = [dict(r) for r in rows if (r["content"] or "").strip()]
    if not targets:
        raise HTTPException(status_code=404, detail="이 프로젝트에는 검토할 문서가 없습니다.")

    meeting_note = note_row["content"]
    transcript_text = "\n".join(
        f"[{t.spokenAt}] {t.speaker}: {t.content}" for t in data.transcripts
    )

    print(
        f"🔎 [문서 갱신 제안(gpt-5) 시작] 프로젝트 {data.projectId} · 대상 문서 {len(targets)}건 "
        f"· 근거 회의록 {note_row['title']!r}"
    )

    results = await asyncio.gather(
        *(
            _revisions_for_document(doc, meeting_note, transcript_text)
            for doc in targets
        ),
        return_exceptions=True,
    )

    revisions: list = []
    failed: list[str] = []
    for doc, result in zip(targets, results):
        if isinstance(result, BaseException):
            logger.exception("문서 갱신 제안 실패: %s", doc["title"], exc_info=result)
            failed.append(doc["title"])
            continue
        revisions.extend(result)

    if failed:
        # 응답 스키마에 실패 목록을 담지 않기로 했다. 로그로만 남는다.
        logger.warning("갱신 제안을 만들지 못한 문서 %d건: %s", len(failed), failed)

    print(f"✅ [문서 갱신 제안 완료] 제안 {len(revisions)}개 · 실패 {len(failed)}건")
    return {"revisions": revisions}


async def _revisions_for_document(
    doc: dict, meeting_note: str, transcript_text: str
) -> list:
    """문서 1건에 대해 gpt-5 를 한 번 호출하고, 줄 위치가 확인된 제안만 남긴다."""
    content = doc["content"]

    async with _generate_semaphore:
        raw = await call_summary_model(
            revision_suggest.DEVELOPER_PROMPT,
            revision_suggest.build(
                document_title=doc["title"],
                document_category=doc["category"],
                document_content=content,
                meeting_note=meeting_note,
                transcript_text=transcript_text,
            ),
            json_mode=True,
        )

    try:
        parsed = parse_json_object(raw)
    except (json.JSONDecodeError, TypeError, ValueError, IndexError):
        logger.error("갱신 제안 JSON 파싱 실패 (%s): %r", doc["title"], (raw or "")[:500])
        raise HTTPException(status_code=502, detail="AI 갱신 제안 결과를 해석하지 못했습니다.")

    return _clean_revisions(parsed.get("revisions"), content, str(doc["id"]))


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


def _clean_revisions(items, content: str, document_id: str) -> list:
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
            "documentId": document_id,
            "anchorLine": line_no,
            "description": str(item.get("description") or "").strip(),
            "content": new_content,
        })

        if len(cleaned) >= revision_suggest.MAX_REVISIONS:
            break

    # 같은 문서 안에서는 줄 번호 순으로 보여주는 편이 읽기 쉽다.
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
