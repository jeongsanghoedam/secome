"""
최종 회의록 프롬프트.

사용처 : POST /ai/meetings/final-summary  →  meetings/service.py 의 generate_final_meeting_summary()
모델   : gpt-5 (llm/client.py 의 call_summary_model)
입력   : FinalMeetingSummaryRequest (회의 정보 + 세션별 회의록 + 전체 STT + 참고 문서 본문)
출력   : 마크다운 최종 회의록

주의
  - **RAG 를 쓰지 않는다.** 참고 문서가 필요하면 백엔드가 referenceDocuments 에
    본문 텍스트를 직접 실어 보내야 한다. (문서 ID 가 아니다)
    회의에는 이미 사람이 고른 참고 문서 목록(meeting_reference_document)이 있어서
    유사도로 추측하는 것보다 그 목록을 그대로 받는 편이 정확하다.
  - sessionSummaries 는 session-summary 로 만든 세션 회의록을 백엔드가 보관해
    다시 넣는 값이다. 요약본이 아니라 마크다운 전문이 그대로 들어온다.
"""
from meetings.prompts.base import MARKDOWN_DEVELOPER_PROMPT
from meetings.schemas import FinalMeetingSummaryRequest

DEVELOPER_PROMPT = MARKDOWN_DEVELOPER_PROMPT


def build(data: FinalMeetingSummaryRequest) -> str:
    prompt = f"다음은 방금 종료된 '{data.meetingTitle}' 회의의 정보와 전체 대화 기록이야. 이를 종합하여 완벽한 '최종 회의록(기획서)'을 마크다운으로 작성해 줘.\n\n"
    if data.purpose:
        prompt += f"- 회의 목적: {data.purpose}\n"
    if data.decisionGoal:
        prompt += f"- 의결 목표: {data.decisionGoal}\n"
    if data.sessionSummaries:
        # summary 가 여러 줄 마크다운(자체 # heading 포함)이라 한 줄 불릿에 담을 수 없다.
        # 세션마다 구분선으로 감싸 경계를 명확히 한다.
        prompt += "\n- 세션별 회의록:\n"
        for s in data.sessionSummaries:
            prompt += f"\n---\n### 세션: {s.title}\n\n{s.summary}\n"
        prompt += "\n---\n"
    if data.transcripts:
        prompt += "\n- 전체 대화 기록(STT):\n"
        for t in data.transcripts:
            prompt += f"  [{t.speaker}]: {t.content}\n"
    if data.referenceDocuments:
        prompt += "\n- 참고 문서:\n"
        for doc in data.referenceDocuments:
            prompt += f"  {doc}\n"
    return prompt
