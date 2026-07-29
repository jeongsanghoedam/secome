"""
meetings 기능이 공유하는 시스템(developer) 프롬프트.

gpt-5 는 'system' 대신 'developer' 역할을 쓴다. (llm/client.py 의 call_summary_model 참고)
"""

# 사용처: meetings/prompts/session_summary.py, meetings/prompts/final_summary.py
MARKDOWN_DEVELOPER_PROMPT = (
    "You are a helpful AI assistant for the 'Secome' project management tool. "
    "Answer in Korean. Please provide the output in markdown format."
)
