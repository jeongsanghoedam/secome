from pydantic import BaseModel


class ChatCompletionRequest(BaseModel):
    userPrompt: str
    # 인증된 요청자 및 현재 프로젝트 컨텍스트 (DB 조회 도구 인가에 필수)
    memberId: int
    projectId: int


class ChatCompletionResponse(BaseModel):
    # 마크다운 답변. 근거가 된 문서·절 이름은 문장 안에 그대로 적힌다.
    # (출처를 구조화해 내려주려면 chat/service.py 에서 조각 목록을 함께 반환하면 된다)
    summary: str
