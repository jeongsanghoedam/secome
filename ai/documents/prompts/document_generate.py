"""
서류 한 건 생성 프롬프트.

사용처 : POST /ai/documents/generate  →  documents/service.py 의 generate_document()
모델   : gpt-5 (llm/client.py 의 call_summary_model)
입력   : DocumentGenerateRequest (프로젝트 이름/설명/인터뷰 문답 + title/description/siblingTitles)
출력   : 마크다운 서류 본문. '# {제목}' 으로 시작한다.

동작 요약
  - 아는 서류(카탈로그 15종)면 documents/catalog.py 의 DOCUMENT_OUTLINES 목차를 그대로 준다.
  - 카탈로그 밖 제목(유저 직접 입력)이면 목차를 LLM 이 스스로 세우게 한다.
  - siblingTitles 로 "함께 만들어지는 다른 서류"를 알려 내용 중복을 막는다.
    이걸 안 넘기면 서류끼리 같은 얘기를 반복하고 용어가 달라진다.
"""
from pathlib import Path

from documents.catalog import (
    DOCUMENT_OUTLINES,
    PRE_MEETING_MINUTES_TITLE,
    resolve_sibling_titles,
)
from documents.prompts.base import MARKDOWN_DEVELOPER_PROMPT
from documents.schemas import DocumentGenerateRequest

# 문서 서식 규칙. 내용·수정 이력은 md 파일 쪽을 볼 것.
# 생성 전용이다 — revision_suggest 에 넣으면 안 되는 이유도 md 상단에 있다.
_FORMAT_RULES = (Path(__file__).parent / "document_format.md").read_text(encoding="utf-8")

DEVELOPER_PROMPT = MARKDOWN_DEVELOPER_PROMPT + "\n\n" + _FORMAT_RULES


def build(data: DocumentGenerateRequest, title: str) -> str:
    """title 은 documents/catalog.py 의 resolve_title() 을 통과한 표준 표기여야 한다."""
    prompt = "[프로젝트 정보]\n"
    prompt += f"- 이름: {data.projectName}\n"
    if data.projectDescription:
        prompt += f"- 설명: {data.projectDescription}\n"

    answered = [qa for qa in data.questions if qa.answer.strip()]
    if answered:
        prompt += "\n[팀의 사전 인터뷰 답변]\n"
        for qa in answered:
            prompt += f"Q. {qa.question.strip()}\nA. {qa.answer.strip()}\n"

    # 사전 회의록은 '문서'가 아니라 '회의 준비 가이드'라서 도입 문구를 달리 준다.
    if title == PRE_MEETING_MINUTES_TITLE:
        intro = "참석자들이 첫 회의 전에 읽고 준비할 수 있는 '사전 회의록(가이드)'"
    else:
        intro = f"'{title}'"

    prompt += f"\n위 정보를 바탕으로 {intro} 문서를 마크다운으로 작성해 줘.\n"
    if data.description:
        prompt += f"이 문서에 담기로 한 내용: {data.description}\n"

    # 아는 서류면 큐레이션된 목차를 주고, 유저가 직접 적은 제목이면 목차를 스스로 세우게 한다.
    outline = DOCUMENT_OUTLINES.get(title)
    if outline:
        prompt += f"\n[포함할 항목]\n{outline}\n"
    else:
        prompt += (
            f"\n[목차]\n'{title}' 라는 이름의 문서라면 일반적으로 어떤 항목이 들어가는지 "
            "먼저 스스로 정한 뒤 그 목차대로 작성할 것. "
            "이 프로젝트에서 그 문서가 실제로 쓰이려면 무엇이 적혀 있어야 하는지를 기준으로 판단할 것.\n"
        )

    peers = resolve_sibling_titles(data.siblingTitles, title)
    if peers:
        prompt += (
            f"\n[함께 만들어지는 다른 서류]\n{', '.join(peers)}\n"
            "위 서류들이 맡을 내용까지 끌어와 쓰지 말고, 이 문서의 범위에만 집중할 것. "
            "다만 프로젝트 이름·기능 명칭·용어는 다른 서류와 어긋나지 않게 프로젝트 설명 그대로 쓸 것.\n"
        )

    prompt += (
        "\n규칙:\n"
        "- 형식·서식은 개발자 프롬프트의 '문서 마크다운 작성 규칙'을 그대로 따를 것.\n"
        "- 이 프로젝트에 맞는 구체적인 내용으로 채울 것. 'TBD'나 '(내용 입력)' 같은 빈칸을 남기지 말 것.\n"
        "- 문장마다 프로젝트 정보·인터뷰 답변 중 어디에 근거하는지 스스로 확인할 것. "
        "다른 프로젝트에 그대로 옮겨도 말이 되는 일반론은 쓰지 말 것.\n"
        f"- 문서 최상단에 '# {title}' 제목을 넣을 것.\n"
    )
    return prompt
