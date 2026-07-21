from fastapi import APIRouter
from schemas.ai_schemas import GenerateRequest
from services.ai_service import ai_service

router = APIRouter()

@router.post("/generate")
def generate_text(req: GenerateRequest):
    # 서비스 계층(ai_service)에 처리를 위임
    result = ai_service.generate(prompt=req.prompt, max_tokens=req.max_tokens)
    return {"input": req.prompt, **result}
