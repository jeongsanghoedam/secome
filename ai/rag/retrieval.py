import logging

from core import database
from core.config import RAG_TOP_K
from rag import chunking, queries, embedding

logger = logging.getLogger("rag.retrieval")


async def sync_project_embeddings(conn, project_id: int) -> int:
    """
    프로젝트 문서 중 조각이 없거나 본문이 바뀐 것만 골라 조각을 다시 만든다.
    변경분은 SQL(updated_at 비교)로 걸러오므로, 바뀐 게 없으면 본문 조회/임베딩 호출이 0건이다.
    반환값은 새로 만든 조각 수. (pgvector 미사용 환경이면 0)

    임베딩 호출은 문서 단위로 나간다 — 한 문서의 조각들을 한 번에 보낸다. 여러 문서를
    한 요청에 몰면 실패 시 어느 문서까지 저장됐는지가 흐려진다.
    """
    if not database.VECTOR_READY:
        return 0

    stale = await queries.fetch_stale_documents(conn, project_id)
    if not stale:
        return 0

    total = 0
    for d in stale:
        pieces = chunking.split_markdown(d["content"] or "")
        if not pieces:
            # 본문이 비었다. 예전 조각이 남아 있으면 지워야 검색에 안 걸린다.
            await queries.replace_document_chunks(conn, d["id"], project_id, d["updated_at"], [])
            continue

        # 조각만 봐도 무슨 문서의 어느 절인지 알 수 있게 맥락을 붙여 임베딩한다.
        # 조각 본문만 넣으면 "- 12% 로 올린다" 같은 파편이 어느 문서 것인지 벡터에 안 남는다.
        texts = [_embed_text(d["title"], p) for p in pieces]
        vectors = await embedding.embed_texts(texts)

        rows = [
            {**p, "vector_literal": embedding.to_pgvector(v)}
            for p, v in zip(pieces, vectors)
        ]
        await queries.replace_document_chunks(conn, d["id"], project_id, d["updated_at"], rows)
        total += len(rows)

    logger.info("프로젝트 %s 조각 동기화: 문서 %d건 → 조각 %d개", project_id, len(stale), total)
    return total


def _embed_text(title: str, piece: dict) -> str:
    """임베딩에 실제로 보내는 문자열. 저장되는 content 와 달리 제목·헤딩이 앞에 붙는다."""
    if piece["heading"]:
        return f"{title} > {piece['heading']}\n{piece['content']}"
    return f"{title}\n{piece['content']}"


async def retrieve_context(
    query: str,
    project_id: int,
    requester_id: int,
    top_k: int = RAG_TOP_K,
) -> list[dict]:
    """
    질의(query)와 의미가 가까운 문서 조각을 검색해 반환한다.

    - 요청자(requester_id)의 프로젝트 멤버십을 강제 검증한다.
    - pgvector가 준비돼 있으면 의미 기반(벡터) 검색, 아니면 키워드(ILIKE) 검색으로 폴백한다.
    - 반환: [{"documentId", "title", "category", "heading", "content"}]

    documentId 를 함께 돌려준다 — 호출자가 답변에 출처 링크를 달 수 있어야 한다.
    LLM 에게 문서 ID 를 뱉게 하면 지어내므로, 프롬프트에는 번호만 노출하고(format_context)
    번호 → documentId 매핑은 이 반환값의 인덱스로 되짚는다.
    """
    async with database.get_db_connection() as conn:
        if not await queries.is_project_member(conn, requester_id, project_id):
            raise queries.AuthorizationError(
                f"요청자(member {requester_id})는 프로젝트 {project_id}에 접근할 권한이 없습니다."
            )

        # 벡터 검색 경로
        if database.VECTOR_READY:
            try:
                await sync_project_embeddings(conn, project_id)
                query_vec = await embedding.embed_text(query)
                literal = embedding.to_pgvector(query_vec)
                rows = await queries.vector_search_chunks(conn, project_id, literal, top_k)
                return [
                    {
                        "documentId": str(r["document_id"]),
                        "title": r["title"],
                        "category": r["category"],
                        "heading": r["heading"],
                        "content": r["content"],
                    }
                    for r in rows
                ]
            except Exception:
                # 벡터 검색이 실패하면 키워드 검색으로 폴백한다.
                logger.exception("벡터 검색 실패 → 키워드 검색 폴백 (project=%s)", project_id)

        # 키워드 폴백: 조각이 아니라 문서 단위다. pgvector 가 없으면 조각도 없기 때문이다.
        # heading 은 빈 문자열이고 본문이 통째로 오므로, 호출자가 잘라 쓴다.
        keyword = query.strip()[:100]
        pattern = f"%{queries._escape_like(keyword)}%"
        rows = await conn.fetch(
            r"""
            SELECT id, category, title, content
            FROM documents
            WHERE project_id = $1
              AND (title ILIKE $2 ESCAPE '\' OR content ILIKE $2 ESCAPE '\')
            ORDER BY created_at DESC
            LIMIT $3
            """,
            project_id, pattern, top_k,
        )
        return [
            {
                "documentId": str(r["id"]),
                "title": r["title"],
                "category": r["category"],
                "heading": "",
                "content": r["content"],
            }
            for r in rows
        ]


def format_context(chunks: list[dict], max_chars_each: int = 2000, start_index: int = 1) -> str:
    """
    검색된 조각들을 LLM 프롬프트에 넣기 좋은 문자열로 직렬화한다.

    라벨이 "문서 N" 이 아니라 "N" 인 이유: 같은 문서의 다른 절이 여러 개 뽑힐 수 있어서,
    "문서" 라고 쓰면 모델이 서로 다른 문서로 오해해 "여러 문서에서 확인된다" 고 답한다.
    출처는 `제목 > 헤딩` 으로 구분해 준다.

    **documentId 는 프롬프트에 넣지 않는다.** 넣으면 모델이 답변에 UUID 를 옮겨 적다가
    한 글자씩 틀린다. 번호만 노출하고, 번호 → documentId 매핑은 호출자가 들고 있는다.

    start_index 는 대화 중 이 도구가 여러 번 호출될 때를 위한 것이다. 번호가 겹치면
    호출자의 출처 목록과 어긋나므로, 이미 붙인 개수 + 1 을 넘겨야 한다.
    """
    if not chunks:
        return "(관련 문서를 찾지 못했습니다.)"
    parts = []
    for i, c in enumerate(chunks, start_index):
        heading = c.get("heading")
        source = f"{c.get('title')} > {heading}" if heading else str(c.get("title"))
        body = (c.get("content") or "")[:max_chars_each]
        parts.append(f"[{i}] ({c.get('category')}) {source}\n{body}")
    return "\n\n".join(parts)
