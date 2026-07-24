import logging

from core import database
from core.config import RAG_TOP_K
from services import db_queries, embedding_service

logger = logging.getLogger("rag_service")

# 임베딩 대상 본문의 최대 길이(문자). 지나치게 긴 문서는 앞부분만 임베딩한다.
_MAX_EMBED_CHARS = 8000


async def sync_project_embeddings(conn, project_id: int) -> int:
    """
    프로젝트 문서 중 임베딩이 없거나 본문이 바뀐 것만 골라 임베딩을 새로 만든다.
    변경분은 SQL(updated_at 비교)로 걸러오므로, 바뀐 게 없으면 본문 조회/임베딩 호출이 0건이다.
    반환값은 새로 임베딩한 문서 수. (pgvector 미사용 환경이면 0)
    """
    if not database.VECTOR_READY:
        return 0

    stale = await db_queries.fetch_stale_documents(conn, project_id)
    if not stale:
        return 0

    texts = [f"[{d['category']}] {d['title']}\n{(d['content'] or '')[:_MAX_EMBED_CHARS]}" for d in stale]
    vectors = await embedding_service.embed_texts(texts)

    for d, vec in zip(stale, vectors):
        literal = embedding_service.to_pgvector(vec)
        await db_queries.upsert_document_embedding(conn, d["id"], project_id, d["updated_at"], literal)

    logger.info("프로젝트 %s 임베딩 동기화: %d건", project_id, len(stale))
    return len(stale)


async def retrieve_context(
    query: str,
    project_id: int,
    requester_id: int,
    top_k: int = RAG_TOP_K,
) -> list[dict]:
    """
    질의(query)와 의미가 가까운 프로젝트 문서를 검색해 컨텍스트 조각으로 반환한다.

    - 요청자(requester_id)의 프로젝트 멤버십을 강제 검증한다.
    - pgvector가 준비돼 있으면 의미 기반(벡터) 검색, 아니면 키워드(ILIKE) 검색으로 폴백한다.
    - 반환: [{"title", "category", "content"}]
    """
    async with database.get_db_connection() as conn:
        if not await db_queries.is_project_member(conn, requester_id, project_id):
            raise db_queries.AuthorizationError(
                f"요청자(member {requester_id})는 프로젝트 {project_id}에 접근할 권한이 없습니다."
            )

        # 벡터 검색 경로
        if database.VECTOR_READY:
            try:
                await sync_project_embeddings(conn, project_id)
                query_vec = await embedding_service.embed_text(query)
                literal = embedding_service.to_pgvector(query_vec)
                rows = await db_queries.vector_search_documents(conn, project_id, literal, top_k)
                return [
                    {"title": r["title"], "category": r["category"], "content": r["content"]}
                    for r in rows
                ]
            except Exception:
                # 벡터 검색이 실패하면 키워드 검색으로 폴백한다.
                logger.exception("벡터 검색 실패 → 키워드 검색 폴백 (project=%s)", project_id)

        # 키워드 폴백: 질의에서 뽑은 단어들로 문서를 훑는다.
        keyword = query.strip()[:100]
        pattern = f"%{db_queries._escape_like(keyword)}%"
        rows = await conn.fetch(
            r"""
            SELECT category, title, content
            FROM documents
            WHERE project_id = $1
              AND (title ILIKE $2 ESCAPE '\' OR content ILIKE $2 ESCAPE '\')
            ORDER BY created_at DESC
            LIMIT $3
            """,
            project_id, pattern, top_k,
        )
        return [{"title": r["title"], "category": r["category"], "content": r["content"]} for r in rows]


def format_context(chunks: list[dict], max_chars_each: int = 2000) -> str:
    """검색된 문서 조각들을 LLM 프롬프트에 넣기 좋은 문자열로 직렬화한다."""
    if not chunks:
        return "(관련 문서를 찾지 못했습니다.)"
    parts = []
    for i, c in enumerate(chunks, 1):
        body = (c.get("content") or "")[:max_chars_each]
        parts.append(f"[문서 {i}] ({c.get('category')}) {c.get('title')}\n{body}")
    return "\n\n".join(parts)
