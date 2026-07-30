"""
세션 요약 회의록 프롬프트 (RAG).

사용처 : POST /ai/meetings/session-summary  →  meetings/service.py 의 generate_session_summary()
모델   : gpt-5 (llm/client.py 의 call_summary_model)
입력   : SessionSummaryRequest + 조립된 STT 텍스트 + rag/retrieval.py 가 찾아온 문서 컨텍스트
출력   : 마크다운 세션 회의록 (논의 핵심 / 결정 사항 / 후속 작업)

주의
  - 6개 엔드포인트 중 **RAG(pgvector)를 쓰는 건 이것뿐**이다.
    따라서 memberId/projectId 로 프로젝트 멤버십이 검증된다. (rag/queries.py)
  - transcript_text 와 rag_context 조립은 service.py 가 한다. 검색 질의도 거기서 만든다.
"""
from meetings.prompts.base import MARKDOWN_DEVELOPER_PROMPT
from meetings.schemas import SessionSummaryRequest

DEVELOPER_PROMPT = MARKDOWN_DEVELOPER_PROMPT


def build(data: SessionSummaryRequest, transcript_text: str, rag_context: str) -> str:
    prompt = f"'{data.meetingTitle}' 회의의 '{data.sessionTitle}' 세션이 종료되었습니다. "
    prompt += "아래 자료를 종합하여 이 세션의 '세션 요약 회의록'을 마크다운으로 작성해 줘. "
    prompt += "논의된 핵심, 결정 사항, 후속 작업(Action Item)을 구분해서 정리할 것.\n\n"
    if data.preMeetingMinutes:
        prompt += f"[사전 회의록]\n{data.preMeetingMinutes}\n\n"
    prompt += f"[세션 대화 기록(STT)]\n{transcript_text}\n\n"
    prompt += f"[RAG로 검색된 관련 프로젝트 문서]\n{rag_context}\n"
    return prompt
