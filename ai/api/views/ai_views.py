from fastapi import APIRouter
from schemas.ai_schemas import (
    ChatCompletionRequest, ChatCompletionResponse,
    SectionSummaryRequest, FinalMeetingSummaryRequest, SessionSummaryRequest,
    DocumentTemplateRecommendRequest, DocumentTemplateRecommendResponse,
    DocumentGenerateRequest, DocumentGenerateResponse,
)
from services.ai_service import ai_service

router = APIRouter()


@router.post("/ai/chat/completions", response_model=ChatCompletionResponse)
async def generate_chat_completions(req: ChatCompletionRequest):
    """실시간 RAG 챗봇 질의응답 (gpt-4.1-nano, JSON 반환)"""
    return await ai_service.generate_agentic_chat_completion(
        user_prompt=req.userPrompt,
        context=req.context,
        output_format=req.outputFormat,
        member_id=req.memberId,
        project_id=req.projectId,
    )


# ---------------------------------------------------------
# 회의 비서 엔드포인트
#   - 즉시 요약(section-summary)은 gpt-4.1-nano, 나머지 요약/생성은 gpt-5
#   - session-summary 만 RAG(pgvector)를 쓴다
# ---------------------------------------------------------

@router.post("/ai/meetings/section-summary")
async def generate_section_summary_endpoint(req: SectionSummaryRequest):
    """식순 종료 시 1~2문장 즉시 중간 요약 (gpt-4.1-nano)"""
    return await ai_service.generate_section_summary(req)


@router.post("/ai/meetings/session-summary")
async def generate_session_summary_endpoint(req: SessionSummaryRequest):
    """세션(식순) 종료 시: 세션 STT + 사전 회의록 + RAG 문서를 종합한 세션 요약 회의록 (gpt-5)"""
    return await ai_service.generate_session_summary(req)


@router.post("/ai/meetings/final-summary")
async def generate_final_meeting_summary_endpoint(req: FinalMeetingSummaryRequest):
    """최종 회의록(Final Meeting Summary) 자동 생성 (gpt-5)"""
    return await ai_service.generate_final_meeting_summary(data=req)


# ---------------------------------------------------------
# 프로젝트 서류 엔드포인트 (회의 정보 없이 프로젝트 정보만 받는다)
# ---------------------------------------------------------

@router.post("/ai/documents/template-recommend", response_model=DocumentTemplateRecommendResponse)
async def recommend_document_templates_endpoint(req: DocumentTemplateRecommendRequest):
    """프로젝트 생성 시: 이름/설명/유형/팀 규모 기반 맞춤형 문서 템플릿 추천 (gpt-5)"""
    return await ai_service.recommend_document_templates(req)


@router.post("/ai/documents/generate", response_model=DocumentGenerateResponse)
async def generate_document_endpoint(req: DocumentGenerateRequest):
    """서류 한 건 생성 (gpt-5). 여러 건은 백엔드가 이 API 를 병렬로 호출한다."""
    return await ai_service.generate_document(data=req)
