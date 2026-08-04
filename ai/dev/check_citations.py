"""
chat/service.py 의 link_citations() 자체 점검.

LLM 이 뱉은 [번호]를 서버가 문서 링크로 바꾸는 지점이다. 여기가 틀리면 답변에 깨진 링크나
`[7]` 같은 찌꺼기가 그대로 사용자에게 나간다.
실행: ai/ 에서  python dev/check_citations.py
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from chat.service import link_citations  # noqa: E402

SPEC = "22222222-2222-2222-2222-222222222222"
NOTE = "11111111-1111-1111-1111-111111111111"

# 조각 5개. 2·3번은 같은 회의록 문서의 다른 절, 5번은 meeting_minutes 회의록이다.
FOUND = [
    {"source": "document", "sourceId": SPEC, "title": "API 명세서", "heading": "인증"},
    {"source": "document", "sourceId": NOTE, "title": "7/29 회의록", "heading": "결정 사항"},
    {"source": "document", "sourceId": NOTE, "title": "7/29 회의록", "heading": "후속 작업"},
    {"source": "document", "sourceId": SPEC, "title": "API 명세서", "heading": "응답 형식"},
    {"source": "minutes", "sourceId": "31", "title": "8/4 정기회의", "heading": "결정 사항"},
]
SPEC_LINK = f"[API 명세서](projects/7/documents/{SPEC})"
NOTE_LINK = f"[7/29 회의록](projects/7/documents/{NOTE})"
MINUTES_LINK = "[8/4 정기회의](projects/7/minutes/31)"


def run(text):
    return link_citations(text, FOUND, 7)


# 단일 인용
assert run("구글만 지원합니다 [1].") == f"구글만 지원합니다 {SPEC_LINK}."

# 여러 문장에 각각
assert run("명세서는 이렇고 [1], 회의에서 바뀌었습니다 [2].") == \
    f"명세서는 이렇고 {SPEC_LINK}, 회의에서 바뀌었습니다 {NOTE_LINK}."

# 붙어 있는 인용 — 서로 다른 문서면 둘 다 남는다
assert run("확인됩니다 [1][2].") == f"확인됩니다 {SPEC_LINK}{NOTE_LINK}."

# 붙어 있는 인용 — **같은 문서면 링크 하나만**. 같은 회의록의 두 절이 함께 뽑히는 흔한 경우다
assert run("회의에서 정했습니다 [2][3].") == f"회의에서 정했습니다 {NOTE_LINK}."

# 떨어져 있으면 같은 문서라도 각각 링크가 된다 (문장마다 근거를 밝히는 게 자연스럽다)
assert run("결정했고 [2]. 담당은 미정입니다 [3].") == \
    f"결정했고 {NOTE_LINK}. 담당은 미정입니다 {NOTE_LINK}."

# 회의록(meeting_minutes) 출처는 minutes 페이지로 링크된다
assert run("이번 회의에서 정했습니다 [5].") == f"이번 회의에서 정했습니다 {MINUTES_LINK}."

# 없는 번호(환각)는 지운다 — `[9]` 가 그대로 남으면 안 된다
assert run("서버는 3대입니다 [9].") == "서버는 3대입니다 ."
assert run("확인됩니다 [1][9].") == f"확인됩니다 {SPEC_LINK}."

# 0 이나 음수 같은 이상한 번호도 지운다
assert run("근거 [0].") == "근거 ."

# 검색을 안 했는데 번호가 있으면 전부 환각 — 찌꺼기를 걷어낸다
assert link_citations("아마 3대일 겁니다 [1].", [], 7) == "아마 3대일 겁니다 ."

# 인용이 없는 답변은 그대로 둔다
assert run("자료를 찾지 못했습니다.") == "자료를 찾지 못했습니다."

# 숫자가 아닌 대괄호는 건드리지 않는다 (마크다운 링크·목록 표기 보호)
keep = "체크리스트 [x] 완료, [참고] 문서를 보세요."
assert run(keep) == keep

# 모델이 스스로 만든 마크다운 링크는 깨뜨리지 않는다
md = "[외부 문서](https://example.com) 를 참고하세요."
assert run(md) == md

# projectId 가 URL 에 들어간다
assert link_citations("[1]", FOUND, 42) == f"[API 명세서](projects/42/documents/{SPEC})"

# 빈 입력
assert run("") == ""
assert link_citations("", [], 7) == ""

print("OK")
