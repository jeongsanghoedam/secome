"""
갱신 대상 문서 선별 프롬프트.

사용처 : POST /ai/documents/revision-document  →  documents/service.py 의 select_revision_documents()
모델   : gpt-4.1-mini, json_mode=True (응답을 JSON 객체로 강제)
입력   : 최종 회의록 전문 + 프로젝트 문서 제목 목록
출력   : {"titles": ["...", ...]}

본문을 보지 않고 **제목만** 보고 고른다. revision-suggest(gpt-5)가 문서 본문을 전부
읽는 무거운 작업이라, 그 앞단에서 대상을 줄이는 용도다. 그래서 모델도 경량(mini)이다.

목록 밖 제목이 와도 service.py 의 _pick_known_titles() 가 걸러낸다.
"""

DEVELOPER_PROMPT = (
    "You are a helpful AI assistant for the 'Secome' project management tool. "
    "Answer in Korean. Respond with a single JSON object and nothing else."
)

# 프롬프트에 실을 회의록 최대 길이. 넘으면 뒤를 버린다.
# 제목만 고르는 작업이라 회의록 앞부분의 결정 사항이면 충분하다.
MAX_MEETING_NOTE_CHARS = 12000


def build(meeting_note: str, document_titles: list[str]) -> str:
    note = meeting_note[:MAX_MEETING_NOTE_CHARS]
    if len(meeting_note) > MAX_MEETING_NOTE_CHARS:
        note += "\n\n(회의록이 길어 이후 내용은 생략되었습니다.)"

    titles = "\n".join(f"- {t}" for t in document_titles)
    return (
        "아래 회의에서 나온 결정 사항을 반영하려면 어떤 문서를 고쳐야 하는지 고르라.\n\n"
        f"[최종 회의록]\n{note}\n\n"
        f"[프로젝트 문서 목록]\n{titles}\n\n"
        "규칙:\n"
        "- 위 목록에 있는 제목만, 한 글자도 바꾸지 말고 그대로 쓸 것. "
        "목록에 없는 문서를 만들어내지 말 것.\n"
        "- 문서 본문은 주어지지 않는다. 제목이 가리키는 내용과 회의 결정이 맞부딪힐 "
        "가능성으로 판단할 것.\n"
        "- 회의 결정과 직접 관련된 문서만 고를 것. 애매하면 빼라 — "
        "고른 문서는 뒤이어 본문 전체를 검토하는 비싼 작업으로 넘어간다.\n"
        "- 고칠 문서가 없으면 빈 배열로 답할 것.\n\n"
        '아래 JSON 형식으로만 답할 것:\n{"titles": ["문서 제목", "..."]}\n'
    )
