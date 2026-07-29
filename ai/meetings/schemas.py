from typing import List, Optional

from pydantic import BaseModel


class TranscriptInput(BaseModel):
    """STT 발화 1건. spokenAt 은 서버가 파싱하지 않고 프롬프트에 그대로 넣는다."""
    speaker: str
    content: str
    spokenAt: str


class SessionSummaryRequest(BaseModel):
    # memberId, projectId 는 RAG 문서 조회 인가에 필수
    memberId: int
    projectId: int
    meetingTitle: str
    sessionTitle: str
    transcripts: List[TranscriptInput] = []
    preMeetingMinutes: Optional[str] = ""


class FinalMeetingSummaryRequest(BaseModel):
    # memberId, projectId 는 프로젝트 문서 열람 인가에 필수
    memberId: int
    projectId: int
    meetingTitle: str
    purpose: Optional[str] = ""
    decisionGoal: Optional[str] = ""
    # 회의 전체 대화 로그(STT). 최종 회의록의 주된 재료다.
    transcripts: List[TranscriptInput] = []
    # 참고 자료로 쓸 프로젝트 문서는 요청으로 받지 않는다. AI 서버가 DB 에서 직접 읽는다.
    # 세션 요약(session-summary 결과)도 더는 입력으로 받지 않는다.
