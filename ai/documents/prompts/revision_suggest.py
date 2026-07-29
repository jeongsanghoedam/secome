"""
문서 갱신 제안 프롬프트.

사용처 : POST /ai/documents/revision-suggest  →  documents/service.py 의 suggest_revisions()
모델   : gpt-5, json_mode=True (응답을 JSON 객체로 강제)
입력   : 최종 회의록(DB 에서 읽음) + STT + 문서 1건의 본문
출력   : {"revisions": [{quote, description, content}]}

문서 1건당 호출 1회다. 한 번에 여러 문서를 담으면 모델이 분량을 배분해 뒤쪽 문서를
건성으로 보고, 인용이 어느 문서 것인지도 섞인다. (documents/generate 와 같은 이유)

핵심 설계 — 줄 번호를 LLM 에게 세게 하지 않는다
  API 응답은 anchorLine(줄 번호)이지만, LLM 에게 줄 번호를 물어보지는 않는다.
  LLM 은 줄을 세지 못하고 그럴듯한 숫자를 만들어낸다. 그래서 여기서는 "고칠 줄을 원문에서
  그대로 인용(quote)" 하게 하고, service.py 가 그 인용을 본문에서 찾아 줄 번호를 역산한다.
  본문에 정확히 1회 없는 인용은 버린다.

  인용은 반드시 한 줄 안에서 끝나야 한다. 응답 계약이 줄 하나(anchorLine)이므로,
  여러 줄에 걸친 인용은 어느 줄을 바꿔야 하는지 특정할 수 없어 service.py 가 버린다.
"""
from documents.prompts.base import JSON_DEVELOPER_PROMPT

DEVELOPER_PROMPT = JSON_DEVELOPER_PROMPT

# 프롬프트에 실을 최대 길이. 넘으면 앞부분만 보고 판단한다.
MAX_DOC_CHARS = 20000
MAX_NOTE_CHARS = 12000
MAX_TRANSCRIPT_CHARS = 8000

# 문서 하나에서 받을 제안 개수 상한.
MAX_REVISIONS = 8


def build(
    document_title: str,
    document_category: str,
    document_content: str,
    meeting_note: str,
    transcript_text: str,
) -> str:
    prompt = (
        f"방금 종료된 회의의 결정 사항을 반영해, 기존 문서 '{document_title}' 에서 "
        "고쳐야 할 줄을 찾아 줘.\n\n"
    )

    prompt += f"[방금 작성된 최종 회의록]\n{meeting_note[:MAX_NOTE_CHARS]}\n\n"

    if transcript_text:
        prompt += f"[회의 전체 발화 기록(STT)]\n{transcript_text[:MAX_TRANSCRIPT_CHARS]}\n\n"

    prompt += (
        f"[검토 대상 문서]\n"
        f"- 제목: {document_title}\n"
        f"- 분류: {document_category}\n"
        f"- 본문:\n{document_content[:MAX_DOC_CHARS]}\n\n"
    )

    prompt += (
        "판단 기준:\n"
        "- 회의에서 내려진 결정 때문에 문서 내용이 **사실과 달라진 줄**만 고른다.\n"
        "- 문체를 다듬거나 표현을 개선하는 제안은 하지 말 것. 내용이 틀어진 곳만 본다.\n"
        "- 회의와 무관한 부분은 건드리지 않는다. 고칠 곳이 없으면 빈 배열을 반환할 것. "
        "억지로 찾아내지 말 것.\n"
        f"- 제안은 최대 {MAX_REVISIONS}개까지. 중요한 것부터.\n\n"
        "각 제안의 필드:\n"
        "- quote: **고칠 줄을 문서 본문에서 글자 그대로 복사한 것.**\n"
        "    · 반드시 위 본문에 있는 문자열이어야 한다. 요약하거나 다시 쓰지 말 것.\n"
        "    · **한 줄만 인용할 것.** 줄바꿈을 포함하지 말 것. 여러 줄을 고쳐야 하면 "
        "제안을 여러 개로 나눌 것.\n"
        "    · 그 줄 전체를 인용할 것. 줄의 일부만 잘라 쓰면 본문에서 여러 곳에 걸려 버려진다.\n"
        "- content: 그 줄을 대체할 **고친 문구 전체**. 원래 줄과 **길이가 비슷해야 한다.**\n"
        "    · 원래 줄이 담고 있던 정보 중 회의에서 바뀌지 않은 것은 **그대로 유지**할 것. "
        "바뀐 부분만 고치고, 나머지 항목이나 조건을 빼먹지 말 것.\n"
        "    · **원래 줄이 다루던 주제 하나만 다룰 것.** 문장을 새로 덧붙이지 말 것. "
        "회의에서 나온 다른 결정을 이 줄에 끼워넣지 말 것 — 그 결정은 그것이 적힌 다른 줄의 "
        "제안에서 다룬다.\n"
        "    · 지금 검토 중인 문서는 이것 하나뿐이다. 다른 문서에 들어갈 내용은 여기서 "
        "다루지 않는다.\n"
        "    · 마크다운 서식(목록 기호, 제목 기호 등)은 원래 줄과 같은 형태를 유지할 것.\n"
        "- description: **이 줄을 왜 이렇게 바꾸는 것이 좋은지에 대한 근거.** "
        "두세 문장, 250자 이내.\n"
        "    · 무엇이 바뀌었다는 서술만 반복하지 말 것. 그건 content 를 보면 이미 안다.\n"
        "    · 그 결정이 **왜 필요했는지**(어떤 문제·제약·불편 때문이었는지)를 쓸 것.\n"
        "    · **근거가 된 대목 하나를 따옴표로 인용**할 것. 딱 하나만. 회의록 전체나 "
        "여러 발화를 옮겨 적지 말 것.\n"
        "    · **이 줄과 관련된 결정만 다룰 것.** 회의에서 나온 다른 결정들을 여기에 "
        "나열하지 말 것. 그 결정들은 각자 해당하는 줄의 제안에서 다룬다.\n"
        "    · 나쁜 예 1: \"회의에서 인증 방식을 단일 방식에서 다중 방식으로 확장했다.\" "
        "(변경 사실만 반복해 근거가 없다)\n"
        "    · 나쁜 예 2: \"회의에서 결정된 사항은 다음과 같다. 인증 방식 확대... "
        "WER 조정... 요약 단위 일원화...\" (이 줄과 무관한 결정까지 나열했다)\n"
        "    · 좋은 예: \"사내 계정을 쓰는 팀원들이 구글 계정이 없어 로그인 자체가 불가능하다는 "
        "문제가 제기됐다('사내 계정 쓰는 분들이 구글 계정이 없어서 GitHub 로그인도 필요합니다'). "
        "현재 문구는 '단일 방식'으로 못박아 두어 이 사용자들을 배제하므로 두 방식을 "
        "허용하도록 고쳐야 한다.\"\n\n"
        "아래 JSON 형식으로만 답할 것:\n"
        '{"revisions": [{"quote": "...", "content": "...", "description": "..."}]}\n'
    )
    return prompt
