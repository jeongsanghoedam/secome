from typing import List, Optional

from pydantic import BaseModel, Field


# ---------------------------------------------------------
# 맞춤형 템플릿 추천
#   프로젝트 생성 시점에 호출되므로 아직 projectId도 문서도 없다. → RAG 미사용
#   프로젝트 이름·설명에 더해 인터뷰 질문·답변 전체를 근거로 추천한다.
# ---------------------------------------------------------

class InterviewQA(BaseModel):
    # 항목이 있다면 질문은 비어 있으면 안 된다 (빈 문자열 422).
    question: str = Field(min_length=1)
    # 답을 건너뛴 질문도 올 수 있다. 빈 답변은 프롬프트에서 뺀다.
    answer: str = ""


class DocumentTemplateRecommendRequest(BaseModel):
    projectName: str = Field(min_length=1)
    projectDescription: Optional[str] = ""
    # 인터뷰 문답. 없어도 이름·설명만으로 추천한다.
    questions: List[InterviewQA] = []


class TemplateSuggestion(BaseModel):
    title: str
    description: str


class DocumentTemplateRecommendResponse(BaseModel):
    # 이 프로젝트에 꼭 필요한 문서
    recommendedTemplates: List[TemplateSuggestion] = []
    # 필수는 아니지만 추가하면 좋은 문서
    additionalTemplates: List[TemplateSuggestion] = []


# ---------------------------------------------------------
# 사전 인터뷰 질문 추천
#   입력은 template-recommend 와 동일하다. 이미 있는 질문·답변을 보고
#   프로젝트를 구체화할 새 질문을 최대 5개 만들어 준다.
# ---------------------------------------------------------

class QuestionRecommendRequest(DocumentTemplateRecommendRequest):
    pass


class RecommendedQuestion(BaseModel):
    recommendQuestion: str


class QuestionRecommendResponse(BaseModel):
    # 최대 5개. 추천할 것이 없으면 빈 배열.
    questions: List[RecommendedQuestion] = []


# ---------------------------------------------------------
# 서류 생성
#   서류 한 건당 요청 한 건. 여러 건을 만들 때는 백엔드가 병렬로 호출한다.
#   한 요청에 여러 서류를 담으면 응답이 길어져 뒤쪽 서류가 껍데기가 되고,
#   요청 하나가 수 분씩 걸려 타임아웃에 걸린다.
# ---------------------------------------------------------

class DocumentGenerateRequest(BaseModel):
    # 프로젝트 정보
    projectName: str = Field(min_length=1)
    projectDescription: Optional[str] = ""
    # 인터뷰 문답. template-recommend 와 같은 형식. 없어도 이름·설명만으로 생성한다.
    questions: List[InterviewQA] = []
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
# 문서 갱신 (회의 종료 후)
#   문서 1건당 요청 1건. 백엔드가 제목·본문·최종 회의록을 주면 고친 전문을 돌려준다.
#   DB 를 보지 않는다 — 요청 본문만으로 완결된다. 저장은 백엔드가 한다.
#
#   여러 건은 백엔드가 병렬로 호출한다. 대상 문서를 고르는 일은
#   revision-document(mini)가 앞단에서 맡는다.
# ---------------------------------------------------------

class DocumentRevisionSuggestRequest(BaseModel):
    # 고칠 문서의 제목. 응답에 그대로 실려 돌아온다 — 병렬 호출에서 응답을 짝짓는 데 쓴다.
    title: str = Field(min_length=1)
    # 고칠 문서의 **현재 본문 전문**(마크다운). 응답이 전문이라 잘라 보내면 안 된다.
    # 20,000자를 넘으면 422 다 (documents/prompts/revision_suggest.py 의 MAX_DOC_CHARS).
    content: str = Field(min_length=1)
    # 근거가 되는 최종 회의록 전문(마크다운).
    meetingNote: str = Field(min_length=1)


class DocumentRevisionSuggestResponse(BaseModel):
    # 요청의 title 을 그대로 돌려준다.
    title: str
    # 회의 결정을 반영해 고친 **문서 전문**. 그대로 저장하면 된다.
    # 고칠 곳이 없으면 원문과 (거의) 같은 내용이 돌아온다.
    content: str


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
