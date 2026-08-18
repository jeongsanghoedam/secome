"""
rag/chunking.py 자체 점검.

검색 품질이 여기서 결정된다. 조각이 잘못 나뉘면 벡터가 흐려지고, 헤딩이 유실되면
"어느 문서의 어느 절" 인용이 깨진다.
실행: ai/ 에서  python dev/check_chunking.py
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from rag.chunking import split_markdown  # noqa: E402


def headings(pieces):
    return [p["heading"] for p in pieces]


# ---------------------------------------------------------
# 헤딩 단위로 나뉘고, 헤딩 문구가 보존된다
# ---------------------------------------------------------
DOC = f"""# 7/29 API 규격 확정 회의

## 논의 핵심
{'- 로그인 방식을 구글 단일로 갈지 소셜 다중으로 갈지 논의했다. ' * 4}

## 결정 사항
{'- GitHub OAuth 도 허용한다. WER 목표를 15% 에서 12% 로 올린다. ' * 4}

## 후속 작업
{'- 인증 모듈을 수정한다. 담당자는 아직 정해지지 않았다. ' * 4}
"""

pieces = split_markdown(DOC)
assert headings(pieces) == ["논의 핵심", "결정 사항", "후속 작업"], headings(pieces)

# 헤딩 줄(`## ...`)은 content 에 들어가지 않는다 — 임베딩할 때 따로 붙이기 때문
assert not any(p["content"].startswith("#") for p in pieces)

# 각 조각은 자기 절 내용만 담는다
assert "로그인" in pieces[0]["content"] and "GitHub" not in pieces[0]["content"]
assert "GitHub" in pieces[1]["content"]

# ---------------------------------------------------------
# 짧은 절은 다음 절에 붙는다 (헤딩만 있는 조각을 만들지 않는다)
#   위 DOC 의 "# 7/29 ..." 는 본문이 없어 다음 절로 넘어갔다
# ---------------------------------------------------------
assert "7/29 API 규격 확정 회의" in pieces[0]["content"]

SHORT = f"""## 개요
한 줄.

## 상세
{'실제 내용이 충분히 긴 절이다. ' * 20}
"""
out = split_markdown(SHORT)
assert headings(out) == ["상세"], headings(out)
assert "개요" in out[0]["content"] and "한 줄." in out[0]["content"]

# 마지막 절이 짧으면 넘길 곳이 없으니 앞 절에 붙인다
TAIL = f"""## 본문
{'충분히 긴 내용이다. ' * 20}

## 비고
짧음.
"""
out = split_markdown(TAIL)
assert headings(out) == ["본문"], headings(out)
assert "짧음." in out[0]["content"]

# ---------------------------------------------------------
# 상한을 넘으면 문단(빈 줄) 단위로 다시 나눈다
# ---------------------------------------------------------
para = "가" * 400
BIG = "## 긴 절\n\n" + "\n\n".join([para] * 6)   # 약 2,400자
out = split_markdown(BIG, max_chars=1000)
assert len(out) >= 2, len(out)
assert all(p["heading"] == "긴 절" for p in out)          # 헤딩은 조각마다 유지된다
assert all(len(p["content"]) <= 1000 for p in out), [len(p["content"]) for p in out]
# 내용이 유실되지 않는다
assert sum(p["content"].count("가") for p in out) == 400 * 6

# ---------------------------------------------------------
# 경계 케이스
# ---------------------------------------------------------
# 본문이 비면 빈 목록 — 호출자가 그 문서의 조각을 지운다
assert split_markdown("") == []
assert split_markdown("   \n\n  ") == []

# 헤딩이 아예 없는 문서도 한 조각으로 나온다 (heading 은 빈 문자열)
plain = "머리말 없이 그냥 쓴 문서다. " * 20
out = split_markdown(plain)
assert len(out) == 1 and out[0]["heading"] == ""

# 문서 전체가 하한 미만이어도 검색은 돼야 하므로 버리지 않는다
out = split_markdown("## 메모\n짧다.")
assert len(out) == 1 and "짧다." in out[0]["content"]

# 문단 하나가 상한을 넘으면 쪼개지 않고 그대로 둔다 (ponytail: 알려진 한계)
out = split_markdown("## 절\n" + "나" * 3000, max_chars=1000)
assert len(out) == 1 and len(out[0]["content"]) == 3000

print("OK")
