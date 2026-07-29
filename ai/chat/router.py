from fastapi import APIRouter

from chat import service
from chat.schemas import ChatCompletionRequest, ChatCompletionResponse

router = APIRouter(prefix="/ai/chat", tags=["Chat"])


@router.post("/completions", response_model=ChatCompletionResponse)
async def generate_chat_completions(req: ChatCompletionRequest):
    """실시간 RAG 챗봇 질의응답 (gpt-4.1-nano, Function Calling)"""
    return await service.run_agentic_chat(
        user_prompt=req.userPrompt,
        context=req.context,
        output_format=req.outputFormat,
        member_id=req.memberId,
        project_id=req.projectId,
    )
