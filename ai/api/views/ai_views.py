from fastapi import APIRouter
from fastapi.responses import StreamingResponse
from schemas.ai_schemas import ChatRequest, SummaryRequest
from services.ai_service import ai_service

router = APIRouter()


@router.post("/chat")
def generate_chat(req: ChatRequest):
    """회의 중 실시간 챗봇 질의응답 (Streaming)"""
    return StreamingResponse(
        ai_service.generate_chat_stream(prompt=req.prompt, max_tokens=req.max_tokens),
        media_type="text/event-stream",
    )


@router.post("/summary")
def generate_summary(req: SummaryRequest):
    """회의 종료 후 텍스트 기반 전체 요약 및 기획서 작성"""
    return ai_service.generate_summary(
        stt_transcript=req.stt_transcript,
        previous_minutes=req.previous_minutes,
    )

