from pydantic import BaseModel
from typing import Optional, List

class ChatCompletionRequest(BaseModel):
    userPrompt: str
    # 인증된 요청자 및 현재 프로젝트 컨텍스트 (DB 조회 도구 인가에 필수)
    memberId: int
    projectId: int
    context: Optional[str] = ""
    outputFormat: str = "chat"
    currentUrl: Optional[str] = ""

class ChatCompletionResponse(BaseModel):
    summary: str

# ---------------------------------------------------------
# 회의 비서 특화 DTO (사전 회의록, 식순 요약, 최종 요약)
# ---------------------------------------------------------

class SectionInput(BaseModel):
    title: str
    expectedDurationMin: int

class TranscriptInput(BaseModel):
    speaker: str
    content: str
    spokenAt: str

class SectionSummaryData(BaseModel):
    title: str
    summary: str

class PreMeetingGenerateRequest(BaseModel):
    meetingTitle: str
    purpose: Optional[str] = ""
    decisionGoal: Optional[str] = ""
    sections: List[SectionInput] = []
    referenceDocuments: List[str] = []

class SectionSummaryRequest(BaseModel):
    sectionTitle: str
    transcripts: List[TranscriptInput] = []

class SectionRevisionRequest(BaseModel):
    sectionTitle: str
    originalSectionSummary: str
    finalMeetingSummary: str

class FinalMeetingSummaryRequest(BaseModel):
    meetingTitle: str
    purpose: Optional[str] = ""
    decisionGoal: Optional[str] = ""
    sectionSummaries: List[SectionSummaryData] = []
    transcripts: List[TranscriptInput] = []
    referenceDocuments: List[str] = []
