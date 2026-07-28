"""
회의 요약 3종.

- section-summary : 식순 직후 1~2문장 즉시 요약 (nano)
- session-summary : 세션 종료 시 RAG 문서까지 참조한 세션 회의록 (gpt-5 + pgvector)
- final-summary   : 회의 종료 시 전체 대화를 종합한 최종 회의록 (gpt-5)
"""
from chat.service import run_agentic_chat
from llm.client import call_summary_model
from meetings.schemas import (
    FinalMeetingSummaryRequest,
    SectionSummaryRequest,
    SessionSummaryRequest,
)
from rag import retrieval

DEVELOPER_PROMPT = (
    "You are a helpful AI assistant for the 'Secome' project management tool. "
    "Answer in Korean. Please provide the output in markdown format."
)


async def generate_section_summary(data: SectionSummaryRequest) -> dict:
    """식순 하나가 끝난 직후 회의 중 실시간 표시용 요약. 가벼운 모델(nano)을 쓴다."""
    print(f"✂️ [식순 즉시요약(nano) 시작] 식순 제목: {data.sectionTitle}")

    prompt = f"다음은 '{data.sectionTitle}' 식순에서 진행된 대화 내용(STT)이야. 핵심 내용과 결정 사항을 1~2문장으로 간결하게 요약해 줘.\n\n"
    for t in data.transcripts:
        prompt += f"[{t.spokenAt}] {t.speaker}: {t.content}\n"

    # nano 경로를 재사용한다. member_id/project_id 를 넘기지 않아 DB 도구는 비활성이다.
    result = await run_agentic_chat(
        user_prompt="대화 내용을 요약해 줘.", context=prompt, output_format="text"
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

    prompt = f"'{data.meetingTitle}' 회의의 '{data.sessionTitle}' 세션이 종료되었습니다. "
    prompt += "아래 자료를 종합하여 이 세션의 '세션 요약 회의록'을 마크다운으로 작성해 줘. "
    prompt += "논의된 핵심, 결정 사항, 후속 작업(Action Item)을 구분해서 정리할 것.\n\n"
    if data.preMeetingMinutes:
        prompt += f"[사전 회의록]\n{data.preMeetingMinutes}\n\n"
    prompt += f"[세션 대화 기록(STT)]\n{transcript_text}\n\n"
    prompt += f"[RAG로 검색된 관련 프로젝트 문서]\n{rag_context}\n"

    result = await call_summary_model(DEVELOPER_PROMPT, prompt)
    return {"sessionSummary": result}


async def generate_final_meeting_summary(data: FinalMeetingSummaryRequest) -> dict:
    """전체 대화 기록을 종합해 최종 회의록 생성. RAG 는 쓰지 않는다."""
    print(f"📊 [최종 회의록 생성(gpt-5) 시작] 회의 제목: {data.meetingTitle}")

    prompt = f"다음은 방금 종료된 '{data.meetingTitle}' 회의의 정보와 전체 대화 기록이야. 이를 종합하여 완벽한 '최종 회의록(기획서)'을 마크다운으로 작성해 줘.\n\n"
    if data.purpose:
        prompt += f"- 회의 목적: {data.purpose}\n"
    if data.decisionGoal:
        prompt += f"- 의결 목표: {data.decisionGoal}\n"
    if data.sectionSummaries:
        prompt += "\n- 식순별 중간 요약:\n"
        for s in data.sectionSummaries:
            prompt += f"  * {s.title}: {s.summary}\n"
    if data.transcripts:
        prompt += "\n- 전체 대화 기록(STT):\n"
        for t in data.transcripts:
            prompt += f"  [{t.speaker}]: {t.content}\n"
    if data.referenceDocuments:
        prompt += "\n- 참고 문서:\n"
        for doc in data.referenceDocuments:
            prompt += f"  {doc}\n"

    result = await call_summary_model(DEVELOPER_PROMPT, prompt)
    return {"finalSummary": result}
