"""
projects 기능이 공유하는 시스템(developer) 프롬프트.

gpt-5 는 'system' 대신 'developer' 역할을 쓴다. (llm/client.py 의 call_summary_model 참고)
"""

# 사용처: projects/prompts/timeline_entry.py
JSON_DEVELOPER_PROMPT = (
    "You are a helpful AI assistant for the 'Secome' project management tool. "
    "Answer in Korean. Output a single JSON object and nothing else."
)
