from typing import List, Optional

from pydantic import BaseModel, Field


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
#   문서 1건당 요청 1건. 백엔드가 제목·본문·최종 회의록을 주면 고칠 줄들을 돌려준다.
#   DB 를 보지 않는다 — 요청 본문만으로 완결된다. 실제 수정·저장은 하지 않는다.
#
#   여러 건은 백엔드가 병렬로 호출한다. 대상 문서를 고르는 일은
#   revision-document(nano)가 앞단에서 맡는다.
# ---------------------------------------------------------

class DocumentRevisionSuggestRequest(BaseModel):
    # 고칠 문서의 제목. 응답에 그대로 실려 돌아온다 — 병렬 호출에서 응답을 짝짓는 데 쓴다.
    title: str = Field(min_length=1)
    # 고칠 문서의 현재 본문 전문(마크다운). anchorLine 은 이 문자열의 줄 번호다.
    content: str = Field(min_length=1)
    # 근거가 되는 최종 회의록 전문(마크다운).
    meetingNote: str = Field(min_length=1)


class DocumentRevision(BaseModel):
    """문서 한 줄에 대한 수정 제안 1건."""
    # 바꿔야 할 줄 (1-based, 요청의 content 기준). LLM 이 센 값이 아니라, 서버가 LLM 이
    # 인용한 원문을 본문에서 찾아 역산한 값이다. 한 줄 안에서 끝나는 제안만 남긴다.
    anchorLine: int
    # 왜 이렇게 바꾸는 것이 좋은지에 대한 근거. 변경 사실 서술이 아니라,
    # 그 결정이 필요했던 문제·제약과 회의록 인용, 현재 문구를 두면 생기는 문제를 담는다.
    description: str
    # 고친 문구. 그 줄을 이 문구로 통째로 교체하면 된다.
    content: str


class DocumentRevisionSuggestResponse(BaseModel):
    # 요청의 title 을 그대로 돌려준다.
    title: str
    # anchorLine 오름차순. 고칠 곳이 없으면 빈 배열.
    revisions: List[DocumentRevision] = []


# ---------------------------------------------------------
# 갱신 대상 문서 선별 (revision-suggest 앞단)
#   제목만 보고 고르므로 본문도 DB 도 필요 없다. 요청 본문만으로 완결된다.
# ---------------------------------------------------------

class RevisionDocumentRequest(BaseModel):
    # 최종 회의록 전문(마크다운). 백엔드가 documents(category=MEETING_NOTE)에서 꺼내 보낸다.
    meetingNote: str = Field(min_length=1)
    # 프로젝트의 모든 문서 제목. 회의록 자신은 빼고 보내는 편이 낫다.
    # 빈 목록이면 고를 것이 없어 LLM 호출이 낭비이므로 422 로 먼저 막는다.
    documentTitles: List[str] = Field(min_length=1)


class RevisionDocumentResponse(BaseModel):
    # documentTitles 의 부분집합. 요청에 없던 제목은 서버가 걸러낸다.
    # 고칠 문서가 없으면 빈 배열.
    titles: List[str] = []
