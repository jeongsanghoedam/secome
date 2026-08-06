"""
프로젝트 연혁 항목 생성이 실데이터로 쓸만한 출력을 내는지 확인하는 측정 도구.

**`projects/service.py` 를 그대로 부른다.** 프롬프트 사본을 들고 있지 않으므로, 여기서 나온
결과가 곧 엔드포인트의 결과다. 프롬프트나 응답 정리 규칙을 고쳤으면 이걸로 다시 잰다.

실행:
    cd ai
    python dev/check_timeline.py <projectId>

    # 반복해서 프롬프트를 고칠 때는 nano 로 (gpt-5 는 구간당 20초~2분)
    GMS_SUMMARY_MODEL=gpt-5-nano python dev/check_timeline.py 9

무엇을 보는가
    1. headline 이 **한 줄로 쓸만하게** 나오는가. 연혁의 본체라 이게 안 되면 기능이 안 선다.
    2. **확정되지 않은 것을 결정으로 올리지 않는가.** 논의·검토·예정을 결정으로 포장하면 못 쓴다.
       (절 이름으로 재지 않는다 — 회의록 절 이름은 회의마다 달라서 형식에 기대면 규칙이 깨진다)
    3. 미래 제안이 **근거를 달고** 나오는가. 근거 없는 제안은 예측이 되고, 예측은 틀리면 죽는다.
    4. 채점이 `NOT_MENTIONED` 와 `NOT_DONE` 을 구분하는가. 합치면 팀을 과소평가한다.

구간을 왜 '주' 가 아니라 '회의' 로 자르나
    한 주에 회의가 한 건인 지금 데이터에서는 둘이 같은 모양이다. 회의로 자르면 앞 구간 결과를
    다음 구간에 먹이는 연쇄가 그대로라, 미결 전환과 제안 채점까지 여기서 확인할 수 있다.
"""
import asyncio
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from core import database  # noqa: E402
from core.config import SUMMARY_MODEL  # noqa: E402
from projects import service  # noqa: E402
from projects.schemas import MeetingNote, TimelineEntryRequest  # noqa: E402

# 저장 상한이 아니라 **접힌 카드 미리보기 줄 수**다. 항목 개수에는 상한이 없고(ADR 0020,
# spec/project-timeline.md), 화면이 접어서 처리한다. 그게 어떻게 보일지 눈으로 보려는 것이다.
FOLD_PREVIEW = 3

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

# 앞 구간이 끝난 뒤부터 이번 회의록 생성까지 만들어진 문서.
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


def to_request(period: dict, previous: dict | None) -> TimelineEntryRequest:
    return TimelineEntryRequest(
        periodLabel=period["label"],
        meetingNotes=[MeetingNote(title=period["meetingTitle"], content=period["minutes"])],
        appliedDocuments=period["appliedDocs"],
        createdDocuments=period["createdDocs"],
        previousEntry=previous,
    )


# ---------------------------------------------------------------------------
# 출력 — 연혁 화면과 같은 모양으로 찍어 눈으로 판정한다
# ---------------------------------------------------------------------------

HEADLINE_MAX_CHARS = 25
VERDICT_MARK = {"DONE": "✔", "NOT_DONE": "✘", "NOT_MENTIONED": "?"}


def render(period: dict, entry: dict) -> None:
    headline = entry.get("headline", "")
    over = f"  ⚠ {len(headline)}자 (권고 {HEADLINE_MAX_CHARS})" if len(headline) > HEADLINE_MAX_CHARS else ""
    print(f"\n● {period['label']}  {headline}{over}")
    print(f"  └ 회의: {period['meetingTitle']}")

    # 전량을 찍되 접힌 카드가 잘릴 위치를 표시한다. 경계 위쪽이 정렬 규칙이 먹었는지 보는 자리다.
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

    review = entry.get("forecastReview", [])
    tally = " ".join(
        f"{mark}{sum(1 for r in review if r.get('verdict') == verdict)}"
        for verdict, mark in VERDICT_MARK.items()
    )
    block(f"지난 제안 채점  ({tally})", review,
          lambda d: f"{VERDICT_MARK.get(d.get('verdict'), '·')} {d.get('statement','')}  "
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
    entries = []
    for index, period in enumerate(periods, start=1):
        print(f"[{index}/{len(periods)}] {period['label']} {period['meetingTitle']} … 생성 중")
        entry = await service.create_timeline_entry(to_request(period, previous))
        render(period, entry)
        entries.append({"period": period["label"], "entry": entry})
        # 다음 구간이 미결 전환과 제안 채점의 기준으로 쓴다 — 연쇄가 이 스크립트의 핵심이다.
        previous = entry

    out = Path(__file__).parent / "check_timeline_output.json"
    out.write_text(json.dumps(entries, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"\n원본 JSON: {out}")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    asyncio.run(main(int(sys.argv[1])))
