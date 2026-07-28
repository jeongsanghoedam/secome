from fastapi import APIRouter
from schemas.ai_schemas import (
    ChatCompletionRequest, ChatCompletionResponse,
    PreMeetingGenerateRequest, PreMeetingGenerateResponse,
    SectionSummaryRequest, SectionRevisionRequest, FinalMeetingSummaryRequest,
    SessionSummaryRequest, TemplateRecommendRequest, MeetingFinalizeRequest,
    DocumentTemplateRecommendRequest, DocumentTemplateRecommendResponse,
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
# ---------------------------------------------------------

@router.post("/ai/meetings/section-summary")
async def generate_section_summary_endpoint(req: SectionSummaryRequest):
    """식순 종료 시 1~2문장 즉시 중간 요약 (gpt-4.1-nano)"""
    return await ai_service.generate_section_summary(req)


@router.post("/ai/meetings/section-revision")
async def revise_section_summary_endpoint(req: SectionRevisionRequest):
    """최종 회의록을 바탕으로 기존 식순 요약본 사후 교정 (gpt-5)"""
    return await ai_service.revise_section_summary(req)


@router.post("/ai/meetings/final-summary")
async def generate_final_meeting_summary_endpoint(req: FinalMeetingSummaryRequest):
    """최종 회의록(Final Meeting Summary) 자동 생성 (gpt-5)"""
    return await ai_service.generate_final_meeting_summary(data=req)


# ---------------------------------------------------------
# RAG 기반 신규 기능 3종 (gpt-5 + pgvector RAG)
# ---------------------------------------------------------

@router.post("/ai/meetings/session-summary")
async def generate_session_summary_endpoint(req: SessionSummaryRequest):
    """세션(식순) 종료 시: 세션 STT + 사전 회의록 + RAG 문서를 종합한 세션 요약 회의록 (gpt-5)"""
    return await ai_service.generate_session_summary(req)


@router.post("/ai/meetings/template-recommend")
async def recommend_meeting_template_endpoint(req: TemplateRecommendRequest):
    """회의 사전: 유저 인풋 + RAG 핵심 문서 기반 맞춤형 회의 템플릿 추천 (gpt-5)"""
    return await ai_service.recommend_meeting_template(req)


@router.post("/ai/meetings/finalize")
async def finalize_meeting_endpoint(req: MeetingFinalizeRequest):
    """회의 종료: 최종 회의록 + 핵심 문서 갱신 제안 생성 후 반환 (저장은 백엔드가 담당, gpt-5)"""
    return await ai_service.finalize_meeting(req)


# ---------------------------------------------------------
# 프로젝트 서류 엔드포인트 (회의 정보 없이 프로젝트 정보만 받는다)
# ---------------------------------------------------------

@router.post("/ai/documents/template-recommend", response_model=DocumentTemplateRecommendResponse)
async def recommend_document_templates_endpoint(req: DocumentTemplateRecommendRequest):
    """프로젝트 생성 시: 이름/설명/유형/팀 규모 기반 맞춤형 문서 템플릿 추천 (gpt-5)"""
    return await ai_service.recommend_document_templates(req)


@router.post("/ai/documents/pre-generate", response_model=PreMeetingGenerateResponse)
async def generate_pre_meeting_documents_endpoint(req: PreMeetingGenerateRequest):
    """회의 전 준비 서류 일괄 생성. 서류마다 gpt-5를 따로 병렬 호출한다."""
    return await ai_service.generate_pre_meeting_documents(data=req)
