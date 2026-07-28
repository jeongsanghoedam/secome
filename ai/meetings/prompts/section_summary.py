"""
식순 즉시 요약 프롬프트.

사용처 : POST /ai/meetings/section-summary  →  meetings/service.py 의 generate_section_summary()
모델   : gpt-4.1-nano (chat/service.py 의 run_agentic_chat 을 재사용)
입력   : SectionSummaryRequest (식순 제목 + 해당 식순의 STT 발화 목록)
출력   : 평문 1~2문장. 회의 중 실시간 표시용이라 마크다운이 아니다.

주의
  - 이 결과물은 여기서 만든 문자열이 run_agentic_chat 의 context 인자로 들어가고,
    실제 user 프롬프트는 "대화 내용을 요약해 줘." 한 줄이다. (USER_PROMPT)
    즉 발화 기록은 시스템 메시지의 [참조 문서] 블록에 실린다.
  - member_id/project_id 를 넘기지 않으므로 DB 조회 도구는 비활성이다.
"""
from meetings.schemas import SectionSummaryRequest

# run_agentic_chat 에 넘기는 user_prompt. 실제 내용은 context(build 결과)에 담긴다.
USER_PROMPT = "대화 내용을 요약해 줘."

# run_agentic_chat 의 output_format. 마크다운이 아니라 평문을 원한다.
OUTPUT_FORMAT = "text"


def build_context(data: SectionSummaryRequest) -> str:
    prompt = f"다음은 '{data.sectionTitle}' 식순에서 진행된 대화 내용(STT)이야. 핵심 내용과 결정 사항을 1~2문장으로 간결하게 요약해 줘.\n\n"
    for t in data.transcripts:
        prompt += f"[{t.spokenAt}] {t.speaker}: {t.content}\n"
    return prompt
