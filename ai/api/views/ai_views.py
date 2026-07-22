from fastapi import APIRouter
from fastapi.responses import StreamingResponse
from schemas.ai_schemas import GenerateRequest
from services.ai_service import ai_service

router = APIRouter()


@router.post("/generate")
def generate_text(req: GenerateRequest):
    # 서비스 계층(ai_service)의 제너레이터를 사용하여 스트리밍 응답 반환
    return StreamingResponse(
        ai_service.generate_stream(prompt=req.prompt, max_tokens=req.max_tokens),
        media_type="text/plain",
    )
