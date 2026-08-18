"""
documents 서비스의 응답 검증 로직 자체 점검.

LLM 응답을 그대로 백엔드에 흘려보내면 안 되는 두 지점만 본다.
실행: ai/ 에서  python dev/check_documents.py
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from documents.service import _looks_complete, _pick_known_titles  # noqa: E402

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
# revision-suggest : 문서를 말없이 요약해 버리는 것을 막는다.
#   응답이 전문이라 이걸 통과시키면 백엔드가 그대로 저장해 본문 대부분이 사라진다.
# ---------------------------------------------------------
LINES = [f"- {i}번 항목입니다. 이 줄은 원문에 있어야 합니다." for i in range(40)]
ORIGINAL = "\n".join(LINES)

# 한 줄만 고친 정상 응답
assert _looks_complete(ORIGINAL.replace("0번 항목", "0번 항목(수정)"), ORIGINAL)

# 고칠 곳이 없어 원문 그대로 돌아온 경우도 정상
assert _looks_complete(ORIGINAL, ORIGINAL)

# 절반 언저리는 통과한다 — 임계값이 어디인지 못박아 둔다
assert _looks_complete("\n".join(LINES[:21]), ORIGINAL)
assert not _looks_complete("\n".join(LINES[:19]), ORIGINAL)

# 모델이 요약해 버린 경우 → 거른다
assert not _looks_complete("\n".join(LINES[:2] + ["...(이하 동일)"]), ORIGINAL)

# 고친 부분만 뽑아 보낸 경우 → 거른다
assert not _looks_complete(LINES[0] + "(수정)", ORIGINAL)

# 빈 응답 → 거른다
assert not _looks_complete("", ORIGINAL)

# 내용이 늘어나는 것은 막지 않는다 (회의 결정으로 문장이 길어질 수 있다)
assert _looks_complete(ORIGINAL + "\n- 추가된 줄", ORIGINAL)

print("OK")
