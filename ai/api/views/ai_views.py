from fastapi import APIRouter
from fastapi.responses import HTMLResponse
from schemas.ai_schemas import (
    ChatCompletionRequest, ChatCompletionResponse,
    PreMeetingGenerateRequest, SectionSummaryRequest, SectionRevisionRequest, FinalMeetingSummaryRequest
)
from services.ai_service import ai_service

router = APIRouter()


@router.post("/api/ai/chat/completions", response_model=ChatCompletionResponse)
async def generate_chat_completions(req: ChatCompletionRequest):
    """문서 컨텍스트를 활용한 RAG 기반 챗봇 질의응답 (JSON 반환)"""
    return await ai_service.generate_agentic_chat_completion(
        user_prompt=req.userPrompt,
        context=req.context,
        output_format=req.outputFormat,
        member_id=req.memberId,
        project_id=req.projectId,
    )



# ---------------------------------------------------------
# 회의 비서 특화 엔드포인트 4종
# ---------------------------------------------------------

@router.post("/api/ai/meetings/pre-generate")
async def generate_pre_meeting_notes_endpoint(req: PreMeetingGenerateRequest):
    """1. 사전 회의록(Pre-meeting minutes) 생성 API"""
    return await ai_service.generate_pre_meeting_notes(data=req)


@router.post("/api/ai/meetings/section-summary")
async def generate_section_summary_endpoint(req: SectionSummaryRequest):
    """식순 종료 시 분기별 중간 요약 생성"""
    return await ai_service.generate_section_summary(req)


@router.post("/api/ai/meetings/section-revision")
async def revise_section_summary_endpoint(req: SectionRevisionRequest):
    """최종 회의록을 바탕으로 기존 식순 요약본 사후 교정"""
    return await ai_service.revise_section_summary(req)


@router.post("/api/ai/meetings/final-summary")
async def generate_final_meeting_summary_endpoint(req: FinalMeetingSummaryRequest):
    """3. 최종 회의록(Final Meeting Summary) 자동 생성 API"""
    return await ai_service.generate_final_meeting_summary(data=req)
