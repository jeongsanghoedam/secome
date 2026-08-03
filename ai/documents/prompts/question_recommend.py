"""
사전 인터뷰 질문 추천 프롬프트.

사용처 : POST /ai/documents/question-recommend  →  documents/service.py 의 recommend_questions()
모델   : gpt-4.1-nano, json_mode=True — 질문 5개 생성은 가벼운 일이고,
         인터뷰 진행 중에 부르는 API 라 gpt-5 의 수십 초 지연을 감당할 수 없다.
입력   : QuestionRecommendRequest (프로젝트 이름/설명 + 기존 인터뷰 질문·답변)
출력   : {"questions": ["질문", ...]}  — recommendQuestion 객체로 감싸는 건 service 가 한다.

이미 있는 질문은 프롬프트에 보여줘 중복을 피하게 하고, 그래도 겹쳐 오면
service 쪽에서 걸러낸다.
"""
from documents.prompts.base import JSON_DEVELOPER_PROMPT
from documents.schemas import QuestionRecommendRequest

DEVELOPER_PROMPT = JSON_DEVELOPER_PROMPT

# 추천 질문 수 상한. 프롬프트와 서버 후처리가 같은 값을 봐야 한다.
MAX_QUESTIONS = 5


def build(data: QuestionRecommendRequest) -> str:
    prompt = (
        "프로젝트를 이제 막 시작하는 팀에게, 프로젝트를 구체화하는 데 필요한 "
        "사전 인터뷰 질문을 새로 만들어 줘.\n\n"
    )
    prompt += f"- 프로젝트 이름: {data.projectName}\n"
    if data.projectDescription:
        prompt += f"- 프로젝트 설명: {data.projectDescription}\n"

    if data.questions:
        prompt += "\n지금까지의 인터뷰 질문과 답변:\n"
        for qa in data.questions:
            answer = qa.answer.strip() or "(아직 답하지 않음)"
            prompt += f"Q. {qa.question.strip()}\nA. {answer}\n"

    prompt += (
        f"\n규칙:\n"
        f"- 새 질문은 최대 {MAX_QUESTIONS}개. 물어볼 가치가 있는 것만 만들고, 없으면 더 적게.\n"
        "- 위에 이미 있는 질문과 겹치는 질문은 만들지 말 것.\n"
        "- 답변에서 드러난 내용을 더 구체화하는 질문을 우선할 것. "
        "(예: 답변이 기능을 언급하면 그 기능의 범위·우선순위를 묻기)\n"
        "- 기획서·요구사항 명세서 같은 프로젝트 문서를 쓸 때 재료가 되는 정보를 "
        "끌어내는 질문일 것. (목표, 타깃 사용자, 핵심 기능, 일정, 팀 구성, 기술적 제약 등)\n"
        "- 각 질문은 한 문장, 예/아니오로 끝나지 않는 열린 질문으로 쓸 것.\n\n"
        '아래 JSON 형식으로만 답할 것:\n{"questions": ["질문1", "질문2"]}\n'
    )
    return prompt
