"""
문서를 검색 단위(조각)로 자른다.

사용처 : rag/retrieval.py 의 sync_project_embeddings()

왜 자르나
  문서 하나를 벡터 하나로 만들면 그 벡터가 문서 안 모든 주제의 평균 지점에 찍힌다.
  주제가 섞인 회의록일수록 흐려져서, "로그인 어떻게 결정됐어" 같은 질문에 잘 안 걸린다.
  걸려도 프롬프트에는 앞부분만 잘려 들어가 정작 결정 사항이 누락된다.

  절 단위로 자르면 조각 하나가 한 가지 얘기만 담아 벡터가 선명해지고, 조각이 짧아
  통째로 프롬프트에 들어간다. 헤딩이 남아 있어 "어느 문서의 어느 절" 까지 인용할 수 있다.

자르는 규칙
  1) 마크다운 헤딩(`#`~`######`) 기준으로 나눈다. 이 프로젝트 문서는 전부 마크다운이라
     헤딩이 곧 의미 경계다. 글자 수로 기계적으로 자르는 것보다 낫다.
  2) 조각이 MIN_CHARS 미만이면 다음 조각에 붙인다. 헤딩만 있고 본문이 한 줄인 절이
     따로 떨어지면 그 벡터는 쓸모가 없다.
  3) 그러고도 MAX_CHARS 를 넘으면 문단(빈 줄) 단위로 다시 나눈다.
"""
import re

# 조각 하나의 목표 상한. 넘으면 문단 단위로 재분할한다.
MAX_CHARS = 1500

# 이보다 짧은 조각은 독립된 검색 단위로 쓸모가 없어 다음 조각에 붙인다.
#
# 처음 100 으로 잡았다가 실측하고 40 으로 내렸다. 회의록의 `## 후속 작업` 은 보통
# 불릿 2~3개(80자 안팎)라 100 에 걸려 `## 결정 사항` 에 병합됐고, 그러면 담당자를
# 묻는 질문이 엉뚱한 절로 간다. GMS 임베딩 실측(text-embedding-3-small, 질문 4개):
#
#     MIN_CHARS=100 → 조각 2개, 1위 적중 1/4
#     MIN_CHARS=40  → 조각 3개, 1위 적중 3/4
#
# 이 값의 목적은 "헤딩만 있고 본문이 사실상 없는 절"을 걷어내는 것이다. 80자짜리
# 불릿 목록은 그 자체로 쓸 만한 검색 단위라 남겨야 한다. 30 으로 더 내려도 위
# 문서에서는 결과가 같았다.
# ponytail: 문서 1건으로 잰 값. 회의록이 쌓이면 다시 재볼 것.
MIN_CHARS = 40

_HEADING = re.compile(r"^(#{1,6})\s+(.*)$")


def split_markdown(content: str, max_chars: int = MAX_CHARS, min_chars: int = MIN_CHARS) -> list[dict]:
    """
    마크다운 본문을 조각 목록으로 나눈다.

    반환: [{"heading": "결정 사항", "content": "- GitHub OAuth 도..."}]
    heading 은 그 조각이 속한 가장 가까운 헤딩 문구(`#` 기호 제외)다. 첫 헤딩보다 앞에
    있는 본문은 heading 이 빈 문자열이다.

    본문이 비어 있으면 빈 목록을 돌려준다 — 호출자가 그 문서의 조각을 지우면 된다.
    """
    sections = _by_heading(content)
    sections = _merge_small(sections, min_chars)

    out = []
    for heading, body in sections:
        for part in _by_size(body, max_chars):
            out.append({"heading": heading, "content": part})
    return out


def _by_heading(content: str) -> list[tuple[str, str]]:
    """헤딩 줄을 경계로 (헤딩, 본문) 목록을 만든다. 헤딩 줄 자체는 본문에 넣지 않는다."""
    sections: list[tuple[str, str]] = []
    heading = ""
    buf: list[str] = []

    for line in (content or "").splitlines():
        m = _HEADING.match(line)
        if not m:
            buf.append(line)
            continue
        body = "\n".join(buf).strip()
        if body or heading:
            sections.append((heading, body))
        heading = m.group(2).strip()
        buf = []

    body = "\n".join(buf).strip()
    if body or heading:
        sections.append((heading, body))
    return sections


def _merge_small(sections: list[tuple[str, str]], min_chars: int) -> list[tuple[str, str]]:
    """
    본문이 min_chars 미만인 절을 다음 절에 붙인다.

    넘길 때 그 절의 헤딩도 본문에 섞어 넘긴다 — 안 그러면 "## 결정 사항" 이라는 사실이
    사라진다. 마지막 절이 짧으면 넘길 곳이 없으니 앞 절에 붙인다.
    """
    out: list[tuple[str, str]] = []
    pending = ""

    for heading, body in sections:
        if pending:
            body = f"{pending}\n{body}".strip()
            pending = ""
        if len(body) < min_chars:
            pending = f"{heading}\n{body}".strip() if heading else body
            continue
        out.append((heading, body))

    if pending:
        if out:
            last_heading, last_body = out[-1]
            out[-1] = (last_heading, f"{last_body}\n{pending}".strip())
        else:
            # 문서 전체가 min_chars 미만이다. 그래도 검색은 돼야 하므로 한 조각으로 남긴다.
            out.append(("", pending))
    return out


def _by_size(body: str, max_chars: int) -> list[str]:
    """max_chars 를 넘는 본문을 문단(빈 줄) 단위로 나눈다."""
    if not body:
        return []
    if len(body) <= max_chars:
        return [body]

    parts: list[str] = []
    cur = ""
    for para in body.split("\n\n"):
        if cur and len(cur) + len(para) + 2 > max_chars:
            parts.append(cur.strip())
            cur = ""
        cur = f"{cur}\n\n{para}" if cur else para
    if cur.strip():
        parts.append(cur.strip())

    # ponytail: 문단 하나가 max_chars 를 넘으면 그대로 둔다. 문장 단위까지 쪼개는 건
    # 한국어 문장 분리가 필요해 비용이 큰데, 마크다운 문서에서 그런 문단은 드물다.
    # 실제로 초과 조각이 자주 보이면 그때 문장 분리를 넣는다.
    return parts
