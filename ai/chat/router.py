from fastapi import APIRouter

from chat import service
from chat.schemas import ChatCompletionRequest, ChatCompletionResponse

router = APIRouter(prefix="/ai/chat", tags=["Chat"])


@router.post("/completions", response_model=ChatCompletionResponse)
async def generate_chat_completions(req: ChatCompletionRequest):
    """
    실시간 RAG 챗봇 질의응답 (gpt-4.1-mini, Function Calling)

    프로젝트 문서를 의미(벡터) 검색해 근거로 삼는다. 근거가 된 문서·절 이름은
    답변 문장 안에 적힌다. 응답은 마크다운 문자열 하나뿐이다.
    """
    return await service.run_agentic_chat(
        user_prompt=req.userPrompt,
        member_id=req.memberId,
        project_id=req.projectId,
    )
