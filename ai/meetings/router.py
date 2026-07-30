from fastapi import APIRouter

from meetings import service, transcribe
from meetings.schemas import (
    FinalMeetingSummaryRequest,
    SessionTranscribeRequest,
    SessionTranscribeResponse,
)

router = APIRouter(prefix="/ai/meetings", tags=["Meetings"])


@router.post("/session-transcribe", response_model=SessionTranscribeResponse)
async def transcribe_session_audio_endpoint(req: SessionTranscribeRequest):
    """세션 녹음(서명된 URL) → 구간 타임스탬프가 붙은 발화 배열 (whisper-1)"""
    return await transcribe.transcribe_session_audio(req)


@router.post("/final-summary")
async def generate_final_meeting_summary_endpoint(req: FinalMeetingSummaryRequest):
    """최종 회의록(Final Meeting Summary) 자동 생성 (gpt-5)"""
    return await service.generate_final_meeting_summary(req)
