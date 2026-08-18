"""
맞춤형 문서 템플릿 추천 프롬프트.

사용처 : POST /ai/documents/template-recommend  →  documents/service.py 의 recommend_templates()
모델   : gpt-5, json_mode=True (응답을 JSON 객체로 강제)
입력   : DocumentTemplateRecommendRequest (프로젝트 이름/설명 + 인터뷰 질문·답변 목록)
출력   : {"recommendedTemplates": [{title, description}], "additionalTemplates": [...]}

동작 요약
  - 고를 수 있는 문서를 documents/catalog.py 의 DOCUMENT_TEMPLATE_CATALOG 14종으로 못박는다.
    자유 생성에 맡기면 프로젝트마다 이름이 달라져("기획서" vs "제품 요건 정의(PRD)")
    실제 서류 생성으로 넘길 수 없다.
  - 그래도 목록 밖 제목이 오면 service.py 의 _clean_template_list() 가 걸러낸다.
  - description 은 한 문장 60자 이내. (실측 평균 31자, 최대 38자)
"""
from documents.catalog import DOCUMENT_TEMPLATE_CATALOG
from documents.prompts.base import JSON_DEVELOPER_PROMPT
from documents.schemas import DocumentTemplateRecommendRequest

DEVELOPER_PROMPT = JSON_DEVELOPER_PROMPT


def build(data: DocumentTemplateRecommendRequest) -> str:
    prompt = "다음 프로젝트를 이제 막 시작하는 팀이 어떤 문서를 만들어야 할지 추천해 줘.\n\n"
    prompt += f"- 프로젝트 이름: {data.projectName}\n"
    if data.projectDescription:
        prompt += f"- 프로젝트 설명: {data.projectDescription}\n"

    answered = [qa for qa in data.questions if qa.answer.strip()]
    if answered:
        prompt += "\n팀이 사전 인터뷰에 이렇게 답했다.\n\n"
        for qa in answered:
            prompt += f"Q. {qa.question.strip()}\nA. {qa.answer.strip()}\n\n"
    else:
        prompt += "\n"

    catalog = "\n".join(f"- {name}" for name in DOCUMENT_TEMPLATE_CATALOG)
    prompt += (
        f"고를 수 있는 문서는 아래 목록뿐이다.\n{catalog}\n\n"
        "이 중에서 두 그룹으로 나눠 고를 것.\n"
        "1) recommendedTemplates: 이 프로젝트라면 반드시 만들어야 하는 핵심 문서 3~5개.\n"
        "2) additionalTemplates: 필수는 아니지만 추가하면 좋은 문서 3~5개.\n\n"
        "규칙:\n"
        "- title은 위 목록의 이름을 한 글자도 바꾸지 말고 그대로 쓸 것. "
        "목록에 없는 문서는 절대 만들어내지 말 것.\n"
        "- 같은 문서를 두 그룹에 중복해서 넣지 말 것.\n"
        "- description은 '이 프로젝트에서 이 문서에 무엇을 적어야 하는지'를 "
        "프로젝트 정보와 인터뷰 답변에 맞춰 구체적으로 쓰되, "
        "반드시 한 문장, 공백 포함 60자 이내로 끊을 것. 일반론을 쓰지 말 것.\n"
        "- 어떤 문서를 고를지는 프로젝트 정보와 인터뷰 답변에서 드러난 성격에 맞게 판단할 것. "
        "(팀이 작으면 문서를 줄이고, 크거나 복잡하면 협업용 문서를 더할 것)\n\n"
        "아래 JSON 형식으로만 답할 것:\n"
        '{"recommendedTemplates": [{"title": "...", "description": "..."}], '
        '"additionalTemplates": [{"title": "...", "description": "..."}]}\n'
    )
    return prompt
