from fastapi import APIRouter

from documents import service
from documents.schemas import (
    DocumentGenerateRequest,
    DocumentGenerateResponse,
    DocumentRevisionSuggestRequest,
    DocumentRevisionSuggestResponse,
    DocumentTemplateRecommendRequest,
    DocumentTemplateRecommendResponse,
)

router = APIRouter(prefix="/ai/documents", tags=["Documents"])


@router.post("/template-recommend", response_model=DocumentTemplateRecommendResponse)
async def recommend_document_templates_endpoint(req: DocumentTemplateRecommendRequest):
    """프로젝트 생성 시: 이름/설명/유형/팀 규모 기반 맞춤형 문서 템플릿 추천 (gpt-5)"""
    return await service.recommend_templates(req)


@router.post("/generate", response_model=DocumentGenerateResponse)
async def generate_document_endpoint(req: DocumentGenerateRequest):
    """서류 한 건 생성 (gpt-5). 여러 건은 백엔드가 이 API 를 병렬로 호출한다."""
    return await service.generate_document(req)


@router.post("/revision-suggest", response_model=DocumentRevisionSuggestResponse)
async def suggest_document_revisions_endpoint(req: DocumentRevisionSuggestRequest):
    """
    회의 종료 후: 프로젝트 문서에서 고쳐야 할 줄을 찾아 revisions 배열로 돌려준다 (gpt-5).

    백엔드는 memberId / projectId / transcripts(STT) 만 보낸다. 근거가 되는 최종 회의록과
    검토 대상 문서 본문은 AI 서버가 DB(documents)에서 직접 읽는다.

    줄 번호는 LLM 이 센 값이 아니다. LLM 이 인용한 원문을 서버가 본문에서 찾아 역산하고,
    유일하게 찾지 못한 제안은 버린다. 실제 수정·저장은 하지 않는다.
    """
    return await service.suggest_revisions(req)
