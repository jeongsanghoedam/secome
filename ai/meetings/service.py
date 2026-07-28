"""
회의 요약 3종.

- section-summary : 식순 직후 1~2문장 즉시 요약 (nano)
- session-summary : 세션 종료 시 RAG 문서까지 참조한 세션 회의록 (gpt-5 + pgvector)
- final-summary   : 회의 종료 시 전체 대화를 종합한 최종 회의록 (gpt-5)

프롬프트 문구는 meetings/prompts/ 에 있다. 여기서는 흐름(자료 조립 → 호출)만 다룬다.
"""
from chat.service import run_agentic_chat
from llm.client import call_summary_model
from meetings.prompts import final_summary, section_summary, session_summary
from meetings.schemas import (
    FinalMeetingSummaryRequest,
    SectionSummaryRequest,
    SessionSummaryRequest,
)
from rag import retrieval


async def generate_section_summary(data: SectionSummaryRequest) -> dict:
    """식순 하나가 끝난 직후 회의 중 실시간 표시용 요약. 가벼운 모델(nano)을 쓴다."""
    print(f"✂️ [식순 즉시요약(nano) 시작] 식순 제목: {data.sectionTitle}")

    # nano 경로를 재사용한다. member_id/project_id 를 넘기지 않아 DB 도구는 비활성이다.
    result = await run_agentic_chat(
        user_prompt=section_summary.USER_PROMPT,
        context=section_summary.build_context(data),
        output_format=section_summary.OUTPUT_FORMAT,
    )
    return {"summary": result.get("summary")}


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
    """전체 대화 기록을 종합해 최종 회의록 생성. RAG 는 쓰지 않는다."""
    print(f"📊 [최종 회의록 생성(gpt-5) 시작] 회의 제목: {data.meetingTitle}")

    result = await call_summary_model(
        final_summary.DEVELOPER_PROMPT,
        final_summary.build(data),
    )
    return {"finalSummary": result}
