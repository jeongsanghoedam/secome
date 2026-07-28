"""
최종 회의록 프롬프트.

사용처 : POST /ai/meetings/final-summary  →  meetings/service.py 의 generate_final_meeting_summary()
모델   : gpt-5 (llm/client.py 의 call_summary_model)
입력   : FinalMeetingSummaryRequest (회의 정보 + 식순별 요약 + 전체 STT + 참고 문서 본문)
출력   : 마크다운 최종 회의록

주의
  - **RAG 를 쓰지 않는다.** 참고 문서가 필요하면 백엔드가 referenceDocuments 에
    본문 텍스트를 직접 실어 보내야 한다. (문서 ID 가 아니다)
  - sectionSummaries 는 section-summary 로 만든 요약을 백엔드가 보관해 다시 넣는 값이다.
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
    return prompt
