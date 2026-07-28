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

# ---------------------------------------------------------
# RAG 기반 신규 기능 DTO (세션 요약 / 템플릿 추천 / 회의 종료 처리)
#   - memberId, projectId는 RAG 문서 조회 인가에 필수
# ---------------------------------------------------------

class SessionSummaryRequest(BaseModel):
    memberId: int
    projectId: int
    meetingTitle: str
    sessionTitle: str
    transcripts: List[TranscriptInput] = []
    preMeetingMinutes: Optional[str] = ""

class TemplateRecommendRequest(BaseModel):
    memberId: int
    projectId: int
    userInput: str

class MeetingFinalizeRequest(BaseModel):
    memberId: int
    projectId: int
    meetingTitle: str
    sectionSummaries: List[SectionSummaryData] = []
    transcripts: List[TranscriptInput] = []

# ---------------------------------------------------------
# 맞춤형 템플릿 추천 DTO
#   프로젝트 생성 시점에 호출되므로 아직 projectId도 문서도 없다. → RAG 미사용
# ---------------------------------------------------------

class DocumentTemplateRecommendRequest(BaseModel):
    projectName: str
    description: Optional[str] = ""
    projectType: Optional[str] = ""
    teamSize: Optional[int] = None

class TemplateSuggestion(BaseModel):
    title: str
    description: str

class DocumentTemplateRecommendResponse(BaseModel):
    # 이 프로젝트에 꼭 필요한 문서
    recommendedTemplates: List[TemplateSuggestion] = []
    # 필수는 아니지만 추가하면 좋은 문서
    additionalTemplates: List[TemplateSuggestion] = []
