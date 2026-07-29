from fastapi import APIRouter

from meetings import service
from meetings.schemas import (
    FinalMeetingSummaryRequest,
    SessionSummaryRequest,
)

router = APIRouter(prefix="/ai/meetings", tags=["Meetings"])


@router.post("/session-summary")
async def generate_session_summary_endpoint(req: SessionSummaryRequest):
    """세션 종료 시: 세션 STT + 사전 회의록 + RAG 문서를 종합한 세션 요약 회의록 (gpt-5)"""
    return await service.generate_session_summary(req)


@router.post("/final-summary")
async def generate_final_meeting_summary_endpoint(req: FinalMeetingSummaryRequest):
    """최종 회의록(Final Meeting Summary) 자동 생성 (gpt-5)"""
    return await service.generate_final_meeting_summary(req)
