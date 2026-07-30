"""
documents 서비스의 응답 검증 로직 자체 점검.

LLM 응답을 그대로 백엔드에 흘려보내면 안 되는 두 지점만 본다.
실행: ai/ 에서  python dev/check_documents.py
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from documents.service import _clean_revisions, _pick_known_titles  # noqa: E402

# ---------------------------------------------------------
# revision-document : 없는 제목을 지어내는 것을 막는다
# ---------------------------------------------------------
ALLOWED = ["요구사항 명세서", "API 명세서", "화면 설계서"]

# 요청에 있던 제목은 그대로 통과, 순서는 LLM 이 준 순서를 따른다
assert _pick_known_titles(["API 명세서", "요구사항 명세서"], ALLOWED) == ["API 명세서", "요구사항 명세서"]

# 없는 제목은 버린다 (백엔드가 매칭에 실패하는 것을 막는 게 이 함수의 존재 이유)
assert _pick_known_titles(["데이터베이스 설계서"], ALLOWED) == []

# 공백만 다르면 같은 문서로 보고, 요청에 적힌 표기로 되돌린다
assert _pick_known_titles(["  API   명세서 "], ALLOWED) == ["API 명세서"]

# 같은 문서를 두 번 골라도 한 번만
assert _pick_known_titles(["API 명세서", "API 명세서"], ALLOWED) == ["API 명세서"]

# 배열이 아니거나 원소가 문자열이 아닌 응답에도 죽지 않는다
assert _pick_known_titles(None, ALLOWED) == []
assert _pick_known_titles("API 명세서", ALLOWED) == []
assert _pick_known_titles([{"title": "API 명세서"}, "화면 설계서"], ALLOWED) == ["화면 설계서"]

# ---------------------------------------------------------
# revision-suggest : anchorLine 은 LLM 이 센 값이 아니라 인용을 역산한 값이다.
#   본문에서 유일하게 찾지 못한 인용은 버려야 한다 — 안 그러면 없는 줄을 가리키는
#   제안이 그대로 올라가고 백엔드가 엉뚱한 줄을 덮어쓴다.
# ---------------------------------------------------------
DOC = (
    "# API 명세서\n"          # 1
    "\n"                       # 2
    "## 인증\n"                # 3
    "로그인은 구글 소셜 로그인만 지원한다.\n"   # 4
    "\n"                       # 5
    "## 응답 형식\n"           # 6
    "모든 응답은 JSON 이다.\n"  # 7
    "모든 응답은 JSON 이다.\n"  # 8  ← 4번과 달리 중복된 줄
)


def one(quote, content="고친 문구", description="근거"):
    return [{"quote": quote, "content": content, "description": description}]


# 줄 전체를 인용하면 그 줄 번호로 역산된다
assert _clean_revisions(one("로그인은 구글 소셜 로그인만 지원한다."), DOC) == [
    {"anchorLine": 4, "description": "근거", "content": "고친 문구"}
]

# 공백이 달라져도 찾는다 (LLM 이 인용을 옮기며 공백을 바꾸는 일이 잦다)
assert _clean_revisions(one("  로그인은   구글 소셜 로그인만 지원한다.  "), DOC)[0]["anchorLine"] == 4

# 줄의 일부만 인용해도 그 줄이 유일하면 받아들인다
assert _clean_revisions(one("구글 소셜 로그인만"), DOC)[0]["anchorLine"] == 4

# 본문에 없는 인용(환각) → 버린다
assert _clean_revisions(one("로그인은 카카오 로그인을 지원한다."), DOC) == []

# 두 줄에서 발견되는 인용 → 위치 특정 불가라 버린다
assert _clean_revisions(one("모든 응답은 JSON 이다."), DOC) == []

# 여러 줄에 걸친 인용 → 응답 계약이 줄 하나라 버린다
assert _clean_revisions(one("## 인증\n로그인은 구글 소셜 로그인만 지원한다."), DOC) == []

# 고친 문구가 비면 적용할 것이 없으므로 버린다
assert _clean_revisions(one("로그인은 구글 소셜 로그인만 지원한다.", content="  "), DOC) == []

# 같은 줄에 두 제안 → 둘 다 줄 전체를 교체하려 해 충돌. 먼저 온 것만 남긴다
dup = one("로그인은 구글 소셜 로그인만 지원한다.", content="첫 번째")
dup += one("로그인은 구글 소셜 로그인만 지원한다.", content="두 번째")
assert [r["content"] for r in _clean_revisions(dup, DOC)] == ["첫 번째"]

# anchorLine 오름차순으로 정렬해 돌려준다 (백엔드가 역순으로 적용하기 편하도록)
mixed = one("모든 응답은 JSON 이다.")  # 버려짐
mixed += one("## 응답 형식")
mixed += one("# API 명세서")
assert [r["anchorLine"] for r in _clean_revisions(mixed, DOC)] == [1, 6]

# 배열이 아니거나 원소가 dict 가 아닌 응답에도 죽지 않는다
assert _clean_revisions(None, DOC) == []
assert _clean_revisions(["로그인은 구글 소셜 로그인만 지원한다."], DOC) == []

print("OK")
