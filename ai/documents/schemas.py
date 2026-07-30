from typing import List, Optional

from pydantic import BaseModel


# ---------------------------------------------------------
# 맞춤형 템플릿 추천
#   프로젝트 생성 시점에 호출되므로 아직 projectId도 문서도 없다. → RAG 미사용
# ---------------------------------------------------------

class DocumentTemplateRecommendRequest(BaseModel):
    projectName: str
    projectDescription: Optional[str] = ""
    projectType: Optional[str] = ""
    teamSize: Optional[int] = None


class TemplateSuggestion(BaseModel):
    title: str
    description: str


class DocumentTemplateRecommendResponse(BaseModel):
    # 이 프로젝트에 꼭 필요한 문서
    recommendedTemplates: List[TemplateSuggestion] = []
    # 필수는 아니지만 추가하면 좋은 문서
    additionalTemplates: List[TemplateSuggestion] = []


# ---------------------------------------------------------
# 서류 생성
#   서류 한 건당 요청 한 건. 여러 건을 만들 때는 백엔드가 병렬로 호출한다.
#   한 요청에 여러 서류를 담으면 응답이 길어져 뒤쪽 서류가 껍데기가 되고,
#   요청 하나가 수 분씩 걸려 타임아웃에 걸린다.
# ---------------------------------------------------------

class DocumentGenerateRequest(BaseModel):
    # 프로젝트 정보
    projectName: str
    projectDescription: Optional[str] = ""
    projectType: Optional[str] = ""
    teamSize: Optional[int] = None
    # 만들 서류
    title: str
    description: Optional[str] = ""
    # 이번에 함께 만드는 다른 서류 제목. 내용이 겹치지 않게 하는 데 쓴다.
    siblingTitles: List[str] = []


class DocumentGenerateResponse(BaseModel):
    # 아는 서류면 표준 표기로 정규화된 제목, 그 외는 요청한 제목 그대로
    title: str
    content: str


# ---------------------------------------------------------
# 문서 갱신 제안 (회의 종료 후)
#   백엔드는 요청자·프로젝트·STT 만 준다. 근거가 되는 최종 회의록과 검토 대상 문서
#   본문은 AI 서버가 DB(documents)에서 직접 읽는다.
#
#   응답은 수정 지점 객체의 평면 배열이다. 실제 수정·저장은 하지 않는다.
# ---------------------------------------------------------

class DocumentRevisionSuggestRequest(BaseModel):
    # memberId, projectId 는 문서 열람 인가에 필수
    memberId: int
    projectId: int
    # 회의 전체 STT. 백엔드에 발화 저장소가 아직 없어 비어 있을 수 있다.
    # 비면 DB 에서 읽은 최종 회의록만 근거로 판단한다.
    transcripts: List["TranscriptInput"] = []


class DocumentRevision(BaseModel):
    """문서 한 줄에 대한 수정 제안 1건."""
    # 수정할 문서. 그대로 PUT /projects/{projectId}/documents/{documentId} 에 쓴다.
    documentId: str
    # 바꿔야 할 줄 (1-based). LLM 이 센 값이 아니라, 서버가 LLM 이 인용한 원문을
    # 본문에서 찾아 역산한 값이다. 한 줄 안에서 끝나는 제안만 남긴다.
    anchorLine: int
    # 왜 이렇게 바꾸는 것이 좋은지에 대한 근거. 변경 사실 서술이 아니라,
    # 그 결정이 필요했던 문제·제약과 회의록/발화 인용, 현재 문구를 두면 생기는 문제를 담는다.
    description: str
    # 고친 문구. 그 줄을 이 문구로 교체하면 된다.
    content: str


class DocumentRevisionSuggestResponse(BaseModel):
    # 프로젝트의 모든 검토 대상 문서에서 나온 제안을 한 배열에 모아 준다.
    # 문서별로 나누지 않고, 각 항목이 documentId 를 들고 있다.
    # 고칠 곳이 없으면 빈 배열.
    revisions: List[DocumentRevision] = []


# meetings 의 STT 발화 타입을 그대로 쓴다. 같은 것을 두 벌 정의하면 어긋난다.
from meetings.schemas import TranscriptInput  # noqa: E402  (전방 참조 해소용으로 아래에 둔다)

DocumentRevisionSuggestRequest.model_rebuild()
