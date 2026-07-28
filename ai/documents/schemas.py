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
