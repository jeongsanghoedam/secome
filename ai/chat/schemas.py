from typing import List, Optional

from pydantic import BaseModel


class ChatCompletionRequest(BaseModel):
    userPrompt: str
    # 인증된 요청자 및 현재 프로젝트 컨텍스트 (DB 조회 도구 인가에 필수)
    memberId: int
    projectId: int
    context: Optional[str] = ""
    outputFormat: str = "chat"
    currentUrl: Optional[str] = ""


class ChatSource(BaseModel):
    """의미 검색이 찾아 답변 근거로 넘긴 문서 조각 1건."""
    # summary 안의 [번호]와 대응한다. 1부터 시작.
    index: int
    # 그 조각이 속한 문서. 프론트가 링크를 걸 때 쓴다.
    documentId: str
    title: str
    # 문서 안의 절 제목. 헤딩이 없는 조각이면 빈 문자열.
    heading: str = ""


class ChatCompletionResponse(BaseModel):
    summary: str
    # 답변에 실제로 인용됐는지와 무관하게, 검색으로 모델에게 넘긴 조각 전부가 들어온다.
    # 모델이 인용하지 않은 항목도 있을 수 있으니 프론트는 summary 안의 [번호]를 기준으로
    # 걸러 쓰면 된다. 의미 검색을 안 썼으면 빈 배열.
    sources: List[ChatSource] = []
