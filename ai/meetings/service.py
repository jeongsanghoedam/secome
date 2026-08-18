"""
회의 요약.

- final-summary : 회의 종료 시 회의 전체 STT 만으로 만드는 최종 회의록 (gpt-5)

요청으로 넘어온 STT 배열만 읽는다 — **DB 를 아예 보지 않는다.**

프롬프트 문구는 meetings/prompts/ 에 있다. 여기서는 흐름(자료 조립 → 호출)만 다룬다.
"""
from llm.client import call_summary_model
from meetings.prompts import final_summary
from meetings.schemas import FinalMeetingSummaryRequest


async def generate_final_meeting_summary(data: FinalMeetingSummaryRequest) -> dict:
    """
    회의 전체 STT 만으로 최종 회의록을 만든다.

    입력이 utterances 하나뿐이고 DB 도 보지 않는다 — 요청 본문만으로 완결되는 순수 생성
    엔드포인트다(documents 의 template-recommend / generate 와 같은 성격). 그래서 멤버십
    검증도 없다. 프로젝트 데이터를 읽지 않으므로 남의 데이터가 새어 나갈 경로가 없다.

    회의 제목·목적·의결 목표도 받지 않는다. 모델이 대화 내용에서 추론한다.
    기존 문서와 부딪히는 지점을 찾는 일은 revision-suggest 가 담당한다.
    """
    print(f"📊 [최종 회의록 생성(gpt-5) 시작] 발화 {len(data.utterances)}건")

    result = await call_summary_model(
        final_summary.DEVELOPER_PROMPT,
        final_summary.build(data),
    )
    return {"finalSummary": result}
