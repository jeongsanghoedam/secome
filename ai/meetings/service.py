"""
회의 요약 2종.

- session-summary : 세션 종료 시 RAG 로 찾은 관련 문서까지 참조한 세션 회의록 (gpt-5 + pgvector)
- final-summary   : 회의 종료 시 회의 전체 STT 만으로 만드는 최종 회의록 (gpt-5)

두 엔드포인트는 서로 연결되지 않는다. final-summary 는 세션 요약도 프로젝트 문서도 받지 않고
요청으로 넘어온 STT 배열만 읽는다 — **DB 를 아예 보지 않는다.**
session-summary 는 세션 단위로 독립해 남아 있고, 이쪽만 DB(RAG)를 쓴다.

프롬프트 문구는 meetings/prompts/ 에 있다. 여기서는 흐름(자료 조립 → 호출)만 다룬다.
"""
from llm.client import call_summary_model
from meetings.prompts import final_summary, session_summary
from meetings.schemas import (
    FinalMeetingSummaryRequest,
    SessionSummaryRequest,
)
from rag import retrieval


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
    회의 전체 STT 만으로 최종 회의록을 만든다.

    입력이 transcripts 하나뿐이고 DB 도 보지 않는다 — 요청 본문만으로 완결되는 순수 생성
    엔드포인트다(documents 의 template-recommend / generate 와 같은 성격). 그래서 멤버십
    검증도 없다. 프로젝트 데이터를 읽지 않으므로 남의 데이터가 새어 나갈 경로가 없다.

    회의 제목·목적·의결 목표도 받지 않는다. 모델이 대화 내용에서 추론한다.
    기존 문서와 부딪히는 지점을 찾는 일은 revision-suggest 가 담당한다.
    """
    print(f"📊 [최종 회의록 생성(gpt-5) 시작] 발화 {len(data.transcripts)}건")

    result = await call_summary_model(
        final_summary.DEVELOPER_PROMPT,
        final_summary.build(data),
    )
    return {"finalSummary": result}
