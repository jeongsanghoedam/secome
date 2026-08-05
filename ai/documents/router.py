from fastapi import APIRouter

from documents import service
from documents.schemas import (
    DocumentGenerateRequest,
    DocumentGenerateResponse,
    DocumentRevisionSuggestRequest,
    DocumentRevisionSuggestResponse,
    DocumentTemplateRecommendRequest,
    DocumentTemplateRecommendResponse,
    QuestionRecommendRequest,
    QuestionRecommendResponse,
    RevisionDocumentRequest,
    RevisionDocumentResponse,
)

router = APIRouter(prefix="/ai/documents", tags=["Documents"])


@router.post("/template-recommend", response_model=DocumentTemplateRecommendResponse)
async def recommend_document_templates_endpoint(req: DocumentTemplateRecommendRequest):
    """프로젝트 생성 시: 이름·설명과 인터뷰 질문·답변 전체를 근거로 맞춤형 문서 템플릿 추천 (gpt-5)"""
    return await service.recommend_templates(req)


@router.post("/question-recommend", response_model=QuestionRecommendResponse)
async def recommend_questions_endpoint(req: QuestionRecommendRequest):
    """프로젝트 생성 시: 기존 인터뷰 문답을 보고 새 인터뷰 질문을 최대 5개 추천 (gpt-4.1-mini)"""
    return await service.recommend_questions(req)


@router.post("/generate", response_model=DocumentGenerateResponse)
async def generate_document_endpoint(req: DocumentGenerateRequest):
    """서류 한 건 생성 (gpt-5). 여러 건은 백엔드가 이 API 를 병렬로 호출한다."""
    return await service.generate_document(req)


@router.post("/revision-document", response_model=RevisionDocumentResponse)
async def select_revision_documents_endpoint(req: RevisionDocumentRequest):
    """
    최종 회의록과 문서 제목 목록만 보고 고쳐야 할 문서 제목을 추린다 (gpt-4.1-mini).

    본문도 DB 도 보지 않는다. 응답 `titles` 는 요청 `documentTitles` 의 부분집합이며,
    목록에 없던 제목은 서버가 걸러낸다. 무거운 revision-suggest 앞단에서 대상을 줄이는 용도.
    """
    return await service.select_revision_documents(req)


@router.post("/revision-suggest", response_model=DocumentRevisionSuggestResponse)
async def suggest_document_revisions_endpoint(req: DocumentRevisionSuggestRequest):
    """
    회의 종료 후: 최종 회의록을 근거로 문서 1건을 고쳐 **전문**으로 돌려준다 (gpt-5).

    백엔드가 제목·현재 본문·최종 회의록을 보낸다. DB 를 보지 않는다. 여러 문서가 필요하면
    이 API 를 병렬로 호출한다 (대상은 revision-document 로 먼저 추리면 된다).

    저장은 하지 않는다. 돌아온 content 를 그대로 PUT 하면 된다.
    """
    return await service.suggest_revisions(req)
