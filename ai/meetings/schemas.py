from typing import List, Optional

from pydantic import BaseModel


class TranscriptInput(BaseModel):
    """STT 발화 1건. spokenAt 은 서버가 파싱하지 않고 프롬프트에 그대로 넣는다."""
    speaker: str
    content: str
    spokenAt: str


class SectionSummaryData(BaseModel):
    """식순별 중간 요약 1건. 최종 회의록 생성 시 입력으로 다시 들어온다."""
    title: str
    summary: str


class SectionSummaryRequest(BaseModel):
    sectionTitle: str
    transcripts: List[TranscriptInput] = []


class SessionSummaryRequest(BaseModel):
    # memberId, projectId 는 RAG 문서 조회 인가에 필수
    memberId: int
    projectId: int
    meetingTitle: str
    sessionTitle: str
    transcripts: List[TranscriptInput] = []
    preMeetingMinutes: Optional[str] = ""


class FinalMeetingSummaryRequest(BaseModel):
    meetingTitle: str
    purpose: Optional[str] = ""
    decisionGoal: Optional[str] = ""
    sectionSummaries: List[SectionSummaryData] = []
    transcripts: List[TranscriptInput] = []
    # 문서 ID 가 아니라 본문 텍스트 배열이다. 백엔드가 조회해 넣어야 한다.
    referenceDocuments: List[str] = []
