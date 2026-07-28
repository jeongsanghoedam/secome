"""
meetings 기능이 공유하는 시스템(developer) 프롬프트.

gpt-5 는 'system' 대신 'developer' 역할을 쓴다. (llm/client.py 의 call_summary_model 참고)
section-summary 는 nano 경로(chat)를 재사용하므로 이 상수를 쓰지 않는다.
"""

# 사용처: meetings/prompts/session_summary.py, meetings/prompts/final_summary.py
MARKDOWN_DEVELOPER_PROMPT = (
    "You are a helpful AI assistant for the 'Secome' project management tool. "
    "Answer in Korean. Please provide the output in markdown format."
)
