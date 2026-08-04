import logging

from core import database
from core.config import RAG_MAX_DISTANCE, RAG_RELATIVE_WINDOW, RAG_TOP_K
from rag import chunking, queries, embedding

logger = logging.getLogger("rag.retrieval")


def apply_relative_window(rows: list[dict], window: float = RAG_RELATIVE_WINDOW) -> list[dict]:
    """
    1등과 window 이상 떨어진 조각을 버린다. rows 는 거리 오름차순이어야 한다.

    절대 임계값만으로는 위태롭다 — 관련/무관 사이 거리 간격이 0.05~0.08 밖에 안 돼서
    (문서 3개 실측) 질문 표현이 조금만 달라져도 컷라인이 엇나간다. 1등을 기준으로 잡으면
    질문마다 자동으로 적응한다.

    대신 이 필터는 **1등을 절대 버리지 않는다.** "관련 문서 없음" 판정은 절대 임계값
    (RAG_MAX_DISTANCE)이 담당한다. 둘의 역할이 다르다.
    """
    if not rows:
        return rows
    # 엡실론이 없으면 컷라인에 정확히 걸친 조각이 부동소수점 오차로 탈락한다.
    # (0.60 + 0.08 == 0.6799999999999999 이라 거리 0.68 이 잘린다)
    cutoff = rows[0]["distance"] + window + 1e-9
    kept = [r for r in rows if r["distance"] <= cutoff]
    if len(kept) < len(rows):
        logger.info(
            "상대 창(+%.2f)으로 조각 %d개 제외 (1등 %.4f, 컷 %.4f)",
            window, len(rows) - len(kept), rows[0]["distance"], cutoff,
        )
    return kept


async def sync_project_embeddings(conn, project_id: int) -> int:
    """
    프로젝트 문서·회의록 중 조각이 없거나 본문이 바뀐 것만 골라 조각을 다시 만든다.
    변경분은 SQL(updated_at 비교)로 걸러오므로, 바뀐 게 없으면 본문 조회/임베딩 호출이 0건이다.
    반환값은 새로 만든 조각 수. (pgvector 미사용 환경이면 0)

    임베딩 호출은 문서 단위로 나간다 — 한 문서의 조각들을 한 번에 보낸다. 여러 문서를
    한 요청에 몰면 실패 시 어느 문서까지 저장됐는지가 흐려진다.
    """
    if not database.VECTOR_READY:
        return 0

    # 삭제는 어떤 원본도 stale 로 만들지 않으므로, 조기 반환보다 먼저 청소한다.
    deleted = await queries.delete_orphan_chunks(conn, project_id)
    deleted += await queries.delete_orphan_minutes_chunks(conn, project_id)
    if deleted:
        logger.info("프로젝트 %s 고아 조각 %d개 삭제", project_id, deleted)

    total = 0

    stale = await queries.fetch_stale_documents(conn, project_id)
    for d in stale:
        total += await _rebuild_chunks(
            conn, d, lambda rows: queries.replace_document_chunks(
                conn, d["id"], project_id, d["updated_at"], rows)
        )

    stale_minutes = await queries.fetch_stale_minutes(conn, project_id)
    for m in stale_minutes:
        total += await _rebuild_chunks(
            conn, m, lambda rows: queries.replace_minutes_chunks(
                conn, m["meeting_id"], project_id, m["updated_at"], rows)
        )

    if stale or stale_minutes:
        logger.info(
            "프로젝트 %s 조각 동기화: 문서 %d건 + 회의록 %d건 → 조각 %d개",
            project_id, len(stale), len(stale_minutes), total,
        )
    return total


async def _rebuild_chunks(conn, row, replace) -> int:
    """원본 한 건(title/content)을 조각내 임베딩하고 replace(rows) 로 저장한다."""
    pieces = chunking.split_markdown(row["content"] or "")
    if not pieces:
        # 본문이 비었다. 예전 조각이 남아 있으면 지워야 검색에 안 걸린다.
        await replace([])
        return 0

    # 조각만 봐도 무슨 문서의 어느 절인지 알 수 있게 맥락을 붙여 임베딩한다.
    # 조각 본문만 넣으면 "- 12% 로 올린다" 같은 파편이 어느 문서 것인지 벡터에 안 남는다.
    texts = [_embed_text(row["title"], p) for p in pieces]
    vectors = await embedding.embed_texts(texts)

    rows = [
        {**p, "vector_literal": embedding.to_pgvector(v)}
        for p, v in zip(pieces, vectors)
    ]
    await replace(rows)
    return len(rows)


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
    질의(query)와 의미가 가까운 문서·회의록 조각을 검색해 반환한다.

    - 요청자(requester_id)의 프로젝트 멤버십을 강제 검증한다.
    - pgvector가 준비돼 있으면 의미 기반(벡터) 검색, 아니면 키워드(ILIKE) 검색으로 폴백한다.
    - 반환: [{"source", "sourceId", "title", "category", "heading", "content"}]
      source 는 'document'|'minutes', sourceId 는 문서 UUID 또는 meeting_id 다.

    sourceId 를 함께 돌려준다 — 호출자가 답변에 출처 링크를 달 수 있어야 한다.
    LLM 에게 ID 를 뱉게 하면 지어내므로, 프롬프트에는 번호만 노출하고(format_context)
    번호 → sourceId 매핑은 이 반환값의 인덱스로 되짚는다.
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
                rows = await queries.vector_search_chunks(
                    conn, project_id, literal, top_k, RAG_MAX_DISTANCE
                )
                rows = apply_relative_window(rows)
                if not rows:
                    logger.info("관련도 컷라인을 넘는 조각이 없음 (project=%s)", project_id)
                doc_ids = list({r["source_id"] for r in rows if r["source"] == "document"})
                paths = await queries.fetch_document_paths(conn, doc_ids)
                return [
                    {
                        "source": r["source"],
                        "sourceId": r["source_id"],
                        "title": r["title"],
                        "category": r["category"],
                        "heading": r["heading"],
                        "content": r["content"],
                        "path": paths.get(r["source_id"], ""),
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
              AND deleted_at IS NULL
              AND (title ILIKE $2 ESCAPE '\' OR content ILIKE $2 ESCAPE '\')
            ORDER BY created_at DESC
            LIMIT $3
            """,
            project_id, pattern, top_k,
        )
        paths = await queries.fetch_document_paths(conn, [str(r["id"]) for r in rows])
        found = [
            {
                "source": "document",
                "sourceId": str(r["id"]),
                "title": r["title"],
                "category": r["category"],
                "heading": "",
                "content": r["content"],
                "path": paths.get(str(r["id"]), ""),
            }
            for r in rows
        ]
        minute_rows = await conn.fetch(
            r"""
            SELECT mm.meeting_id, mm.title, mm.content
            FROM meeting_minutes mm
            JOIN meeting m ON m.id = mm.meeting_id
            WHERE m.project_id = $1
              AND (mm.title ILIKE $2 ESCAPE '\' OR mm.content ILIKE $2 ESCAPE '\')
            ORDER BY mm.created_at DESC
            LIMIT $3
            """,
            project_id, pattern, top_k,
        )
        found += [
            {
                "source": "minutes",
                "sourceId": str(r["meeting_id"]),
                "title": r["title"],
                "category": "회의록",
                "heading": "",
                "content": r["content"],
                "path": "",
            }
            for r in minute_rows
        ]
        return found[:top_k]


def format_context(chunks: list[dict], max_chars_each: int = 2000, start_index: int = 1) -> str:
    """
    검색된 조각들을 LLM 프롬프트에 넣기 좋은 문자열로 직렬화한다.

    출처는 `[N] (분류) 제목 > 헤딩` 으로 붙인다. **모델은 이 N 으로만 인용한다.**
    서버가 답변에서 `[N]` 을 실제 문서 링크로 치환한다(chat/service.py 의 link_citations).

    **documentId 는 프롬프트에 넣지 않는다.** 넣으면 모델이 답변에 UUID 를 옮겨 적다가
    한 글자씩 틀린다. 번호는 짧아서 안 틀린다 — 그게 이 간접 참조의 이유다.

    start_index 는 도구가 대화 중 여러 번 호출될 때 번호가 겹치지 않게 하기 위한 것이다.
    호출자가 이미 넘긴 조각 수 + 1 을 준다.
    """
    if not chunks:
        return "(관련 문서를 찾지 못했습니다.)"
    parts = []
    for i, c in enumerate(chunks, start_index):
        heading = c.get("heading")
        source = f"{c.get('title')} > {heading}" if heading else str(c.get("title"))
        location = _location_label(c)
        body = (c.get("content") or "")[:max_chars_each]
        parts.append(f"[{i}] ({c.get('category')}) {source} (위치: {location})\n{body}")
    return "\n\n".join(parts)


def _location_label(chunk: dict) -> str:
    """조각이 어디 있는지 사람이 말하듯 쓴 라벨. '이 문서 어디 있어?' 답변의 재료다."""
    if chunk.get("source") == "minutes":
        return "회의록"
    path = chunk.get("path")
    return f"문서함의 {path} 폴더" if path else "문서함 최상위"
