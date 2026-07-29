"""
회의 요약 2종.

- session-summary : 세션 종료 시 RAG 로 찾은 관련 문서까지 참조한 세션 회의록 (gpt-5 + pgvector)
- final-summary   : 회의 종료 시 전체 대화 로그 + 프로젝트 문서 전체를 종합한 최종 회의록 (gpt-5)

두 엔드포인트는 서로 연결되지 않는다. final-summary 는 세션 요약을 입력으로 받지 않고
전체 대화 로그를 직접 읽는다. session-summary 는 세션 단위로 독립해 남아 있다.

프롬프트 문구는 meetings/prompts/ 에 있다. 여기서는 흐름(자료 조립 → 호출)만 다룬다.
"""
import logging

from fastapi import HTTPException

from core import database
from llm.client import call_summary_model
from meetings.prompts import final_summary, session_summary
from meetings.schemas import (
    FinalMeetingSummaryRequest,
    SessionSummaryRequest,
)
from rag import queries, retrieval

logger = logging.getLogger("meetings.service")


async def generate_session_summary(data: SessionSummaryRequest) -> dict:
    """세션 STT + 사전 회의록 + RAG로 찾은 관련 문서를 종합해 세션 요약 회의록 생성."""
    print(f"🧩 [세션 요약 회의록(gpt-5+RAG) 시작] 세션: {data.sessionTitle}")

    transcript_text = "\n".join(
        f"[{t.spokenAt}] {t.speaker}: {t.content}" for t in data.transcripts
    )

    # RAG: 세션 주제/대화를 질의로 삼아 관련 프로젝트 문서를 검색
    rag_query = f"{data.meetingTitle} {data.sessionTitle}\n{transcript_text[:1500]}"
    chunks = await retrieval.retrieve_context(rag_query, data.projectId, data.memberId)
    rag_context = retrieval.format_context(chunks)

    result = await call_summary_model(
        session_summary.DEVELOPER_PROMPT,
        session_summary.build(data, transcript_text, rag_context),
    )
    return {"sessionSummary": result}


async def generate_final_meeting_summary(data: FinalMeetingSummaryRequest) -> dict:
    """
    전체 대화 로그 + 프로젝트 문서 전체를 종합해 최종 회의록을 만든다.

    참고 문서는 요청으로 받지 않고 DB 에서 직접 읽는다. RAG(유사도 상위 N건)가 아니라
    전량이라, 회의 결정이 어느 문서와 부딪히는지 놓치지 않는다.
    """
    async with database.get_db_connection() as conn:
        if not await queries.is_project_member(conn, data.memberId, data.projectId):
            # rag/retrieval.py 는 AuthorizationError 를 그대로 올려 500 이 되지만,
            # 여기서는 처음부터 403 으로 내려준다.
            logger.warning(
                "최종 회의록 인가 거부: member=%s project=%s", data.memberId, data.projectId
            )
            raise HTTPException(status_code=403, detail="해당 프로젝트에 접근할 권한이 없습니다.")

        rows = await queries.fetch_all_documents(conn, data.projectId)

    documents = [dict(r) for r in rows]
    print(
        f"📊 [최종 회의록 생성(gpt-5) 시작] 회의 제목: {data.meetingTitle} · "
        f"발화 {len(data.transcripts)}건 · 참고 문서 {len(documents)}건"
    )

    result = await call_summary_model(
        final_summary.DEVELOPER_PROMPT,
        final_summary.build(data, final_summary.build_documents_block(documents)),
    )
    return {"finalSummary": result}
