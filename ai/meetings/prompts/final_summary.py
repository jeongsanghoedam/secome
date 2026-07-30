"""
최종 회의록 프롬프트.

사용처 : POST /ai/meetings/final-summary  →  meetings/service.py 의 generate_final_meeting_summary()
모델   : gpt-5 (llm/client.py 의 call_summary_model)
입력   : FinalMeetingSummaryRequest — utterances(Utterance 배열) 하나뿐
출력   : 마크다운 최종 회의록

주의
  - **재료는 STT 하나뿐이다.** 백엔드가 저장해 둔 회의 전체 발화를 배열로 받아 그것만 읽는다.
  - **회의 제목·목적·의결 목표를 받지 않는다.** 모델이 대화에서 파악해 제목까지 직접 쓴다.
  - **화자 정보가 없다.** utterances 원소가 Utterance(startSeconds/endSeconds/text)라서
    "누가 말했는지" 를 알 수 없다. 그래서 프롬프트에서 화자를 지어내지 말라고 못 박는다 —
    이 경고가 없으면 모델이 그럴듯한 이름을 만들어 붙인다.
  - **프로젝트 문서를 참조하지 않는다.** 예전에는 AI 서버가 documents 를 전량 조회해 함께
    넣었지만 제거했다. 회의록은 그 회의에서 실제로 나온 말만 근거로 삼는다. 기존 문서와
    부딪히는 지점을 찾는 일은 revision-suggest 엔드포인트가 따로 담당한다.
"""
from meetings.prompts.base import MARKDOWN_DEVELOPER_PROMPT
from meetings.schemas import FinalMeetingSummaryRequest

DEVELOPER_PROMPT = MARKDOWN_DEVELOPER_PROMPT

# 프롬프트에 실을 최대 길이.
#
# 정상 회의를 거르는 선이 아니라 **폭주 입력 방어선**이다. 한국어 STT 는 타임스탬프
# 접두사까지 합쳐 대략 분당 400~500자쯤 쌓이므로 5~6시간 분량이다. 여기 걸리는 요청은
# 회의가 길어서가 아니라 뭔가 잘못된 것으로 본다.
#
# 예전 값은 30,000자(한 시간 남짓)였는데, 결정은 보통 회의 후반에 나므로 회의록
# 생성이라는 목적과 정면으로 부딪혔다. 잘려도 응답은 200 이라 백엔드가 알 방법도 없다.
#
# 진짜 컨텍스트 한계는 GMS 프록시 뒤라 확인할 수 없다. 넉넉히 잡아두고, GMS 가
# 400/502 로 거절하기 시작하면 그때 내린다.
# ponytail: 실측 없이 잡은 값. GMS 가 거절하면 내리고, 잘림이 잦으면 응답에 플래그 추가.
MAX_UTTERANCE_CHARS = 150000


def _timestamp(seconds: float) -> str:
    """녹음 시작 기준 초를 mm:ss 로. 한 시간을 넘으면 h:mm:ss 로 늘어난다."""
    total = int(seconds)
    if total >= 3600:
        return f"{total // 3600}:{total // 60 % 60:02d}:{total % 60:02d}"
    return f"{total // 60}:{total % 60:02d}"


def build(data: FinalMeetingSummaryRequest) -> str:
    prompt = (
        "다음은 방금 종료된 회의의 전체 대화 기록(STT)이다. "
        "이것만을 근거로 완성된 '최종 회의록'을 마크다운으로 작성해 줘.\n"
        "회의 제목과 목적은 따로 주어지지 않으니 대화 내용에서 파악할 것.\n"
    )

    prompt += (
        "\n## 전체 대화 기록(STT)\n"
        "각 줄은 `[녹음 시작 기준 시각] 발화` 형식이다. **화자 정보는 없다.**\n\n"
    )
    # 빈 배열은 여기 오지 않는다 — 스키마가 min_length=1 로 422 를 먼저 낸다.
    lines = []
    used = 0
    for u in data.utterances:
        line = f"[{_timestamp(u.startSeconds)}] {u.text}"
        if used + len(line) > MAX_UTTERANCE_CHARS:
            lines.append("(대화가 길어 이후 발화는 생략되었습니다.)")
            break
        lines.append(line)
        used += len(line)
    prompt += "\n".join(lines) + "\n"

    prompt += (
        "\n작성 규칙:\n"
        "- **근거는 위 대화 기록뿐이다.** 대화에 없는 내용을 채워 넣지 말 것. "
        "프로젝트 문서나 지난 회의 기록은 주어지지 않았으므로 추측하지 말 것.\n"
        "- 첫 줄은 대화에서 파악한 회의 주제를 제목(`# ...`)으로 쓸 것. "
        "주제를 특정할 수 없으면 `# 회의록` 으로 둘 것.\n"
        "- 회의 목적과 의결 목표도 주어지지 않았다. 대화에서 드러나면 적고, "
        "드러나지 않으면 그 항목을 만들지 말 것.\n"
        "- 대화에서 확정되지 않은 것을 결정 사항으로 쓰지 말 것. 논의만 있었다면 "
        "'논의'로 남기고, 미결이면 미결로 적을 것.\n"
        "- **화자를 지어내지 말 것.** 대화 기록에 화자 정보가 없으므로 사람 이름이나 "
        "'A 참석자' 같은 표기를 만들어 붙이지 말고, 논의된 내용 중심으로 서술할 것. "
        "대화 안에서 이름이 직접 불린 경우에만 그 이름을 쓸 수 있다.\n"
        "- 담당자와 기한은 **대화에서 명시된 경우에만** 후속 작업에 적을 것. "
        "누가 맡을지 드러나지 않으면 담당자를 비워 두고 '담당 미정'으로 남길 것.\n"
        "- 대립하는 의견이 있었다면 누가 말했는지가 아니라 **어떤 입장들이 있었는지**로 정리할 것.\n"
        "- 시각([mm:ss])은 근거 위치를 밝힐 때만 인용하고, 회의록 본문을 시간순 나열로 "
        "만들지 말 것. 주제별로 묶을 것.\n"
    )
    return prompt
