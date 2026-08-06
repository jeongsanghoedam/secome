"""
프로젝트 연혁 항목 프롬프트.

사용처 : POST /ai/projects/timeline-entry  →  projects/service.py 의 create_timeline_entry()
모델   : gpt-5 (llm/client.py 의 call_summary_model, json_mode)
입력   : TimelineEntryRequest — 한 구간의 회의록·문서 변화 + 직전 구간 항목
출력   : 연혁 항목 JSON 한 덩어리

규칙의 근거는 `backend/docs/spec/project-timeline.md` 이고, 아래 문구는 프로젝트 9 의 실데이터
3구간으로 측정해 다듬은 것이다(2026-08-06). 고치기 전에 `dev/check_timeline.py` 로 다시 재 볼 것.

측정에서 확인한 것
  - **개수 상한을 두면 안 된다.** 5건으로 잘라 봤더니 잘린 미결·제안이 다음 구간의 추적에서
    빠졌고, 모델이 상한을 목표치로 읽어 오히려 개수가 늘었다(미결 3건 → 5건).
    상한 대신 **중요한 순서로 정렬**만 요구한다.
  - **미결은 담당이 미정인 것만 본다.** "기한 미정" 까지 넣었더니 같은 말이 열네 줄 반복됐다.
    이 규칙 하나로 14건이 1건이 됐다.
  - **채점은 세 값이어야 한다.** 두 값으로 재면 근거가 "언급 없음" 인 것들이 전부 미처리로
    몰려, 한 구간이 여덟 건 미처리로 나왔다.
  - **결정은 형식이 아니라 확정성으로 가른다.** 처음에는 "`결정 사항` 절이 없으면 0건" 이라는
    형식 기준이었는데, 그 절이 없는 회의록 하나가 실행마다 0건과 6건 사이를 오갔다. 그리고
    6건 쪽(`Next.js 채택`, `무료배송 5만원`)이 사실에 가까웠다 — 회의록 작성이 절을 빠뜨렸을
    뿐 회의는 그것들을 정했다. **절 이름이 흔들리는 것을 아는데 절 이름에 기대면 규칙이 깨진다.**
"""
import json

from projects.prompts.base import JSON_DEVELOPER_PROMPT
from projects.schemas import TimelineEntryRequest

DEVELOPER_PROMPT = JSON_DEVELOPER_PROMPT

# 프롬프트에 실을 회의록 총 길이의 상한.
#
# 정상 구간을 거르는 선이 아니라 **폭주 입력 방어선**이다. 회의록 한 건이 2~3천 자이고 한 주에
# 회의가 다섯 건이어도 1만 5천 자 언저리라, 여기 걸리는 요청은 구간이 길어서가 아니라 뭔가
# 잘못된 것으로 본다.
# ponytail: 실측 없이 잡은 값. GMS 가 거절하기 시작하면 내린다.
MAX_MEETING_NOTE_CHARS = 60000

HEADLINE_MAX_CHARS = 25
ITEM_MAX_CHARS = 40

_OUTPUT_FORMAT = """{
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

_RULES = f"""
1. **headline** — 이 구간을 대표하는 한 줄. {HEADLINE_MAX_CHARS}자 이내, 명사형으로 끝낼 것.
   회의 제목을 그대로 베끼지 말고 **그 회의가 남긴 결과**를 쓸 것.
   (나쁨: "2차 회의 진행" / 좋음: "반품 기한 30일로 확대")

2. **decisions** — 회의록이 **확정된 것으로 적은 것만** 넣는다.
   "~하기로 했다", "~로 확정", 표로 못 박은 배정과 수치가 결정이다.
   "~를 검토하기로", "~가 필요해 보인다", "~할 예정" 은 결정이 아니다.
   **`결정 사항` 같은 절이 있는지로 판단하지 말 것.** 회의록의 절 이름은 회의마다 다르다 —
   절이 없어도 역할 배정표나 확정된 수치가 있으면 그건 결정이다.
   **확정된 것이 하나도 없으면 빈 배열로 둔다.** 0 을 피하려 지어내지 말 것 —
   없다고 말할 수 있는 것이 이 항목의 값어치다.
   확정된 것이 열 건 있으면 **열 건 다 넣는다.** 대신 **프로젝트에 영향이 큰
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


def build(data: TimelineEntryRequest) -> str:
    parts = [
        "다음은 한 프로젝트의 한 구간(1주)에 일어난 일이다. "
        "이것만을 근거로 연혁 항목 하나를 JSON 으로 만들어 줘.\n",
        f"\n## 이번 구간\n기간: {data.periodLabel}\n",
        _meeting_notes_section(data),
        "\n\n### 이 구간에 실제로 문서에 반영된 변경\n",
        _bullets(data.appliedDocuments, "(없음 — 이번 구간에 문서에 반영된 변경이 없다)"),
        "\n\n### 이 구간에 새로 만들어진 문서\n",
        _bullets(data.createdDocuments, "(없음)"),
        "\n\n## 지난 구간 항목\n",
        _previous_section(data),
        "\n\n## 작성 규칙\n",
        _RULES,
        "\n## 출력 형식 — 이 JSON 객체 하나만 출력할 것\n",
        _OUTPUT_FORMAT,
    ]
    return "".join(parts)


def _meeting_notes_section(data: TimelineEntryRequest) -> str:
    lines = []
    used = 0
    for note in data.meetingNotes:
        block = f"\n### 회의: {note.title}\n\n{note.content}\n"
        if used + len(block) > MAX_MEETING_NOTE_CHARS:
            lines.append("\n(회의록이 길어 이후 회의는 생략되었습니다.)\n")
            break
        lines.append(block)
        used += len(block)
    return "".join(lines)


def _bullets(titles: list[str], empty_text: str) -> str:
    return "\n".join(f"- {title}" for title in titles) if titles else empty_text


def _previous_section(data: TimelineEntryRequest) -> str:
    if not data.previousEntry:
        return "(없음 — 이번이 첫 구간이다. resolved 와 forecastReview 는 빈 배열로 둘 것)"
    return "```json\n" + json.dumps(data.previousEntry, ensure_ascii=False, indent=2) + "\n```"
