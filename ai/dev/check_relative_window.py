"""
rag/retrieval.py 의 apply_relative_window() 자체 점검.

검색 결과에서 무관한 조각을 잘라내는 필터다. 잘못 자르면 정답 조각이 사라지고,
안 자르면 무관한 조각이 프롬프트를 오염시킨다.
실행: ai/ 에서  python dev/check_relative_window.py
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from rag.retrieval import apply_relative_window  # noqa: E402


def rows(*distances):
    """거리 오름차순 행 목록. 실제 SQL 이 ORDER BY 로 이 순서를 보장한다."""
    return [{"distance": d, "tag": i} for i, d in enumerate(distances)]


def kept(result):
    return [r["distance"] for r in result]


# 1등 0.60, 창 0.08 → 0.68 까지 통과
assert kept(apply_relative_window(rows(0.60, 0.64, 0.68, 0.72), 0.08)) == [0.60, 0.64, 0.68]

# 전부 촘촘하면 전부 남는다
assert kept(apply_relative_window(rows(0.60, 0.61, 0.62), 0.08)) == [0.60, 0.61, 0.62]

# 전부 흩어져 있으면 1등만 남는다
assert kept(apply_relative_window(rows(0.60, 0.80, 0.95), 0.08)) == [0.60]

# **1등은 절대 버리지 않는다.** 창이 0 이어도 남는다 —
# "관련 문서 없음" 판정은 절대 임계값(RAG_MAX_DISTANCE)의 몫이지 이 함수가 아니다.
assert kept(apply_relative_window(rows(1.90), 0.0)) == [1.90]
assert len(apply_relative_window(rows(0.60, 0.70), 0.0)) == 1

# 경계값은 포함한다 (<=). 0.68 은 정확히 컷라인이라 살아야 한다
assert kept(apply_relative_window(rows(0.60, 0.68), 0.08)) == [0.60, 0.68]

# 기본값(2.0)은 무필터다 — 지금 동작이 바뀌지 않는다는 보장
assert len(apply_relative_window(rows(0.10, 0.90, 1.50, 1.99))) == 4

# 빈 입력
assert apply_relative_window([]) == []

# 원본 리스트를 건드리지 않는다
src = rows(0.60, 0.90)
apply_relative_window(src, 0.08)
assert len(src) == 2

print("OK")
