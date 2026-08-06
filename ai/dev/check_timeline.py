"""
프로젝트 연혁(timeline) 항목 생성이 실데이터로 쓸만한 출력을 내는지 확인하는 측정 도구.

**엔드포인트도 테이블도 만들기 전에 돌리는 것이 목적이다.** 여기서 출력이 못 쓸 물건이면
스키마와 spec 을 다시 짜야 하므로, 프롬프트를 먼저 실데이터에 부딪혀 본다.

실행:
    cd ai
    python dev/check_timeline.py <projectId>

    # 반복해서 프롬프트를 고칠 때는 nano 로 (gpt-5 는 구간당 20초~2분)
    GMS_SUMMARY_MODEL=gpt-5-nano python dev/check_timeline.py 9

무엇을 보는가 — 이 셋이 이 스크립트의 존재 이유다.
    1. headline 이 **한 줄로 쓸만하게** 나오는가. 연혁의 본체라 이게 안 되면 기능이 안 선다.
    2. `결정 사항` 절이 없는 회의록에서 결정을 **0건으로 정직하게** 내는가.
       지어내면 못 쓴다 — 지금 프로젝트 9 의 회의록 3건 중 1건이 그런 모양이다.
    3. 미래 제안이 **근거를 달고** 나오는가. 근거는 회의록의 보류·미결과 담당/기한 미정
       액션 아이템에서만 와야 한다. 근거 없는 제안은 예측이 되고, 예측은 틀리면 죽는다.

구간을 왜 '주' 가 아니라 '회의' 로 자르나
    지금 DB 는 데이터가 하루에 몰려 있어 주 단위로 자르면 칸이 하나뿐이다. 시간 재배치
    (backend/2026-08-06-project-timeline-plan.md 3장) 이후에는 주당 회의가 1건이 되므로,
    회의 하나를 한 구간으로 보면 **재배치 후와 같은 모양**이 된다. 앞 구간 결과를 다음
    구간에 먹이는 연쇄도 그대로라, 미결 전환과 제안 채점까지 여기서 확인할 수 있다.

프롬프트가 왜 이 파일 안에 있나
    아직 spec 전이라 정식 위치를 정하지 않았다. 출력이 쓸만하다고 판단되면
    ai/timeline/prompts/ 로 옮기고 이 스크립트는 그쪽을 import 하도록 바꾼다.
"""
import asyncio
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from core import database  # noqa: E402
from core.config import SUMMARY_MODEL  # noqa: E402
from llm.client import call_summary_model, parse_json_object  # noqa: E402

# ---------------------------------------------------------------------------
# 프롬프트
# ---------------------------------------------------------------------------

DEVELOPER_PROMPT = (
    "You are a helpful AI assistant for the 'Secome' project management tool. "
    "Answer in Korean. Output a single JSON object and nothing else."
)

# 항목 한 줄의 길이 상한. 연혁은 읽는 글이 아니라 훑는 뷰라, 문장이 길어지면 화면이 무너진다.
HEADLINE_MAX_CHARS = 25
ITEM_MAX_CHARS = 40

# **항목 개수에는 상한을 두지 않는다.**
#
# 2차 측정에서 결정을 5건으로 잘라 봤는데, 잘린 것들이 전부 진짜 결정이었다. 개수를 줄이면
# 연혁이 사실을 왜곡한다. 더 나쁜 것은 미결과 제안이다 — 이 둘은 다음 구간의 resolved 와
# forecastReview 입력이라, 상한에 잘린 항목은 **추적에서 영구 누락된다.**
#
# 화면이 길어지는 문제는 저장이 아니라 표시에서 푼다: 접힌 카드에 위 몇 건만 보이고
# 펼치면 전부 나온다. 그래서 프롬프트에는 상한 대신 **중요한 순서로 정렬**만 요구한다.
#
# 아래 값은 저장 상한이 아니라 **접힌 카드 미리보기 줄 수**다. 화면이 실제로 어떻게 보일지
# 이 스크립트에서 눈으로 확인하기 위한 것이다.
FOLD_PREVIEW = 3

OUTPUT_FORMAT = """{
  "headline": "이 구간을 대표하는 한 줄",
  "decisions":   [{"statement": "무엇을 정했나", "rationale": "왜"}],
  "changedDocs": [{"title": "문서 제목", "summary": "무엇이 바뀌었나"}],
  "openIssues":  [{"statement": "아직 안 정해진 것", "reason": "왜 미결인가"}],
  "resolved":    [{"statement": "지난 구간 미결 중 해결된 것", "evidence": "무엇으로 해결됐나"}],
  "forecasts":   [{"horizon": "NEXT | AFTER_NEXT",
                   "statement": "다음에 할 일",
                   "reason": "이 제안의 근거",
                   "confidence": "HIGH | LOW"}],
  "forecastReview": [{"statement": "지난 구간이 제안했던 것",
                      "verdict": "DONE | NOT_DONE | NOT_MENTIONED",
                      "evidence": "그렇게 판정한 근거"}]
}"""

RULES = f"""
1. **headline** — 이 구간을 대표하는 한 줄. {HEADLINE_MAX_CHARS}자 이내, 명사형으로 끝낼 것.
   회의 제목을 그대로 베끼지 말고 **그 회의가 남긴 결과**를 쓸 것.
   (나쁨: "2차 회의 진행" / 좋음: "반품 기한 30일로 확대")

2. **decisions** — 회의록에 **결정으로 명시된 것만** 넣는다.
   `결정 사항` 같은 절이 없으면 **빈 배열로 둔다.** 논의만 된 것, 목표나 마일스톤을
   결정으로 올리지 말 것. 없으면 없다고 하는 것이 이 항목의 값어치다.
   회의록에 결정이 열 건 있으면 **열 건 다 넣는다.** 대신 **프로젝트에 영향이 큰
   순서로 정렬**할 것 — 화면은 앞에서부터 보여준다.

3. **changedDocs** — 아래 '실제 반영된 문서 변경' 목록에 있는 문서만 넣는다.
   목록에 없는 문서를 지어내지 말 것. 무엇이 바뀌었는지는 회의록에서 찾아 한 줄로 쓴다.

4. **openIssues** — 아래 둘만 넣는다. 개수는 제한하지 않는다.
   ① 회의록의 보류·다음 회의 안건  ② **담당이 미정인** 액션 아이템
   **기한만 미정인 것은 넣지 않는다.** 기한 미정은 흔해서 정보량이 없고, 전부 올리면
   "~기한 미정" 이 열 줄 반복된다. 이건 개수 제한이 아니라 **무엇을 미결로 볼 것인가**의
   규칙이다. 조건에 맞는 것은 몇 건이든 전부 넣고, **오래 끌 위험이 큰 순서로 정렬**한다.

5. **resolved** — 지난 구간 openIssues 중 이번 회의록이나 문서 변경으로 처리된 것.
   지난 구간이 없으면 빈 배열.

6. **forecasts** — **근거 없이 만들지 않는다.** 근거로 쓸 수 있는 것은 셋뿐이다:
   openIssues, 담당·기한이 미정인 액션 아이템, 회의록에 적힌 다음 단계.
   `horizon`은 다음 구간이면 `NEXT`, 그다음 구간이면 `AFTER_NEXT`.
   `NEXT`는 근거가 분명한 것만 넣고 `confidence`를 `HIGH`로,
   `AFTER_NEXT`는 근거가 약해도 되지만 `reason`은 반드시 채우고 `confidence`를 `LOW`로.
   개수는 제한하지 않되 **근거가 강한 순서로 정렬**한다.
   **댈 근거가 없으면 빈 배열로 둔다.** 지어낸 제안은 이 기능을 망가뜨린다.
   개수를 채우려 억지로 만들지 말고, 줄이려 근거 있는 것을 빼지도 말 것.

7. **forecastReview** — 지난 구간의 forecasts 를 **하나도 빠짐없이** 채점한다.
   지난 구간이 없으면 빈 배열. 판정은 셋이다.
   - `DONE` — 이번 회의록이나 문서 변경에서 **처리가 확인된다.**
   - `NOT_DONE` — **처리되지 않았음이 확인된다.** (예: 회의에서 다시 미루기로 함)
   - `NOT_MENTIONED` — 회의록·문서 변경에 **언급이 없어 알 수 없다.**

   **`NOT_MENTIONED` 을 `NOT_DONE` 으로 쓰지 말 것.** 근거가 "언급 없음" 이면 그건
   안 했다는 증거가 아니라 **판정할 수 없다**는 뜻이다. 실제로 안 한 것과, 했지만 회의에서
   얘기하지 않은 것은 다르다. 둘을 합치면 채점이 팀을 실제보다 나쁘게 평가한다.

8. 모든 문자열은 한국어. headline 을 뺀 각 항목은 {ITEM_MAX_CHARS}자 내외의 **한 줄**로 쓴다.
   설명 문단을 쓰지 말 것 — 이건 읽는 글이 아니라 훑는 목록이다.
"""


def build_prompt(period: dict, previous_entry: dict | None) -> str:
    parts = [
        "다음은 한 프로젝트의 한 구간(1주에 해당)에 일어난 일이다. "
        "이것만을 근거로 연혁 항목 하나를 JSON 으로 만들어 줘.\n",
        f"\n## 이번 구간\n기간: {period['label']}\n",
        f"\n### 회의: {period['meetingTitle']}\n",
        "\n### 회의록\n",
        period["minutes"],
        "\n\n### 이 회의로 실제 반영된 문서 변경\n",
    ]
    parts.append(
        "\n".join(f"- {t}" for t in period["appliedDocs"]) if period["appliedDocs"]
        else "(없음 — 이번 구간에 문서에 반영된 변경이 없다)"
    )
    parts.append("\n\n### 이 구간에 새로 만들어진 문서\n")
    parts.append(
        "\n".join(f"- {t}" for t in period["createdDocs"]) if period["createdDocs"]
        else "(없음)"
    )

    parts.append("\n\n## 지난 구간 항목\n")
    if previous_entry is None:
        parts.append("(없음 — 이번이 첫 구간이다. resolved 와 forecastReview 는 빈 배열로 둘 것)")
    else:
        parts.append("```json\n" + json.dumps(previous_entry, ensure_ascii=False, indent=2) + "\n```")

    parts.append("\n\n## 작성 규칙\n")
    parts.append(RULES)
    parts.append("\n## 출력 형식 — 이 JSON 객체 하나만 출력할 것\n")
    parts.append(OUTPUT_FORMAT)
    return "".join(parts)


# ---------------------------------------------------------------------------
# 데이터 수집
# ---------------------------------------------------------------------------

# 회의록이 있는 회의만 구간이 된다. 회의록 없는 회의(테스트·중복 생성)를 세면
# 숫자만 부풀고 칸을 열면 비어 있다 — 연혁 집계 규칙과 같게 맞춘다.
MEETINGS_SQL = """
SELECT m.id, m.title, m.start_at, mm.content AS minutes, mm.created_at AS minutes_at
  FROM meeting m
  JOIN meeting_minutes mm ON mm.meeting_id = m.id AND mm.deleted_at IS NULL
 WHERE m.project_id = $1
 ORDER BY m.start_at
"""

# 실제로 문서를 바꾼 것은 APPLIED 뿐이다. 같은 문서를 여러 번 고쳤어도 한 줄로 본다.
APPLIED_SQL = """
SELECT DISTINCT document_title
  FROM document_revision_suggestions
 WHERE meeting_id = $1 AND status = 'APPLIED'
"""

# 앞 회의 시작 ~ 이번 회의록 생성 사이에 만들어진 문서. 회의 도중에 만든 문서가
# 그 회의 구간에 붙는다.
CREATED_DOCS_SQL = """
SELECT title
  FROM documents
 WHERE project_id = $1 AND deleted_at IS NULL
   AND created_at > $2 AND created_at <= $3
 ORDER BY created_at
"""


async def collect_periods(conn, project_id: int) -> list[dict]:
    meetings = await conn.fetch(MEETINGS_SQL, project_id)
    if not meetings:
        return []

    project_created = await conn.fetchval(
        "SELECT created_at AT TIME ZONE 'UTC' FROM project WHERE id = $1", project_id
    )

    periods = []
    # 첫 구간의 문서 수집 시작점은 프로젝트 생성 시각이다.
    window_start = project_created
    for row in meetings:
        applied = [r["document_title"] for r in await conn.fetch(APPLIED_SQL, row["id"])]
        created = [
            r["title"]
            for r in await conn.fetch(CREATED_DOCS_SQL, project_id, window_start, row["minutes_at"])
        ]
        periods.append({
            "meetingId": row["id"],
            "meetingTitle": row["title"],
            "label": row["start_at"].strftime("%Y-%m-%d"),
            "minutes": row["minutes"],
            "appliedDocs": applied,
            "createdDocs": created,
        })
        # 다음 구간의 시작점은 이번 회의 시작이 아니라 **이번 구간의 끝(회의록 생성 시각)** 이다.
        # 회의 시작으로 잡으면 회의 도중에 만든 문서가 이번 구간과 다음 구간에 두 번 들어간다.
        window_start = row["minutes_at"]
    return periods


# ---------------------------------------------------------------------------
# 출력 — 연혁 화면과 같은 모양으로 찍어 눈으로 판정한다
# ---------------------------------------------------------------------------

def render(period: dict, entry: dict) -> None:
    headline = entry.get("headline", "")
    over = f"  ⚠ {len(headline)}자 (상한 {HEADLINE_MAX_CHARS})" if len(headline) > HEADLINE_MAX_CHARS else ""
    print(f"\n● {period['label']}  {headline}{over}")
    print(f"  └ 회의: {period['meetingTitle']}")

    # 전량을 찍되 접힌 카드가 잘릴 위치를 표시한다. 저장은 전부, 접는 건 화면뿐이라는 걸
    # 눈으로 확인하기 위한 것이다. 경계 위쪽이 정렬 규칙이 제대로 먹었는지 보는 자리다.
    def block(title: str, items: list, fmt) -> None:
        print(f"\n  [{title}] {len(items)}건")
        for index, item in enumerate(items):
            if index == FOLD_PREVIEW:
                print(f"    ┈┈ 접힘 경계 (외 {len(items) - FOLD_PREVIEW}건) ┈┈")
            print(f"    · {fmt(item)}")

    block("결정", entry.get("decisions", []),
          lambda d: f"{d.get('statement','')}  ← {d.get('rationale','')}")
    block("문서 변경", entry.get("changedDocs", []),
          lambda d: f"{d.get('title','')}: {d.get('summary','')}")
    block("미결", entry.get("openIssues", []),
          lambda d: f"{d.get('statement','')}  ({d.get('reason','')})")
    block("해결됨", entry.get("resolved", []),
          lambda d: f"{d.get('statement','')}  ← {d.get('evidence','')}")
    # 제안은 horizon 이 화면에서 다른 칸(차주 / 2주 후)으로 가므로 나눠 찍는다.
    forecasts = entry.get("forecasts", [])
    for horizon in ("NEXT", "AFTER_NEXT"):
        block(f"제안 {horizon}", [f for f in forecasts if f.get("horizon") == horizon],
              lambda d: f"[{d.get('confidence','')}] "
                        f"{d.get('statement','')}  ← {d.get('reason','')}")
    verdict_mark = {"DONE": "✔", "NOT_DONE": "✘", "NOT_MENTIONED": "?"}
    review = entry.get("forecastReview", [])
    tally = " ".join(
        f"{mark}{sum(1 for r in review if r.get('verdict') == v)}"
        for v, mark in verdict_mark.items()
    )
    block(f"지난 제안 채점  ({tally})", review,
          lambda d: f"{verdict_mark.get(d.get('verdict'), '·')} {d.get('statement','')}  "
                    f"← {d.get('evidence','')}")


async def main(project_id: int) -> None:
    print(f"model={SUMMARY_MODEL}  project={project_id}")

    async with database.get_db_connection() as conn:
        periods = await collect_periods(conn, project_id)

    if not periods:
        print("회의록이 있는 회의가 없습니다. 다른 projectId 를 주세요.")
        return
    print(f"구간 {len(periods)}개 — 회의록 있는 회의 기준\n")

    previous = None
    raw_entries = []
    for index, period in enumerate(periods, start=1):
        print(f"[{index}/{len(periods)}] {period['label']} {period['meetingTitle']} … 생성 중")
        raw = await call_summary_model(
            DEVELOPER_PROMPT, build_prompt(period, previous), json_mode=True
        )
        entry = parse_json_object(raw)
        render(period, entry)
        raw_entries.append({"period": period["label"], "entry": entry})
        # 다음 구간이 미결 전환과 제안 채점의 기준으로 쓴다 — 연쇄가 이 스크립트의 핵심이다.
        previous = entry

    out = Path(__file__).parent / "check_timeline_output.json"
    out.write_text(json.dumps(raw_entries, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"\n원본 JSON: {out}")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    asyncio.run(main(int(sys.argv[1])))
