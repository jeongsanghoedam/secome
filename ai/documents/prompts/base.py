"""
documents 기능이 공유하는 시스템(developer) 프롬프트.

gpt-5 는 'system' 대신 'developer' 역할을 쓴다. (llm/client.py 의 call_summary_model 참고)
"""

# 사용처: documents/prompts/document_generate.py → POST /ai/documents/generate
MARKDOWN_DEVELOPER_PROMPT = (
    "You are a helpful AI assistant for the 'Secome' project management tool. "
    "Answer in Korean. Please provide the output in markdown format."
)

# 사용처: documents/prompts/template_recommend.py → POST /ai/documents/template-recommend
# 주의: 응답을 JSON 으로 강제하므로(json_mode=True) 여기서도 JSON 만 답하라고 못박는다.
JSON_DEVELOPER_PROMPT = (
    "You are a helpful AI assistant for the 'Secome' project management tool. "
    "Answer in Korean. Respond with a single JSON object and nothing else."
)
