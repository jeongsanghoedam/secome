from core.database import get_db_connection


class AuthorizationError(Exception):
    """요청자가 해당 리소스(프로젝트)에 접근할 권한이 없을 때 발생시키는 예외."""
    pass


async def is_project_member(conn, member_id: int, project_id: int) -> bool:
    """요청자가 해당 프로젝트의 멤버인지 확인한다."""
    query = "SELECT 1 FROM project_member WHERE project_id = $1 AND member_id = $2 LIMIT 1"
    row = await conn.fetchrow(query, project_id, member_id)
    return row is not None


def _escape_like(keyword: str) -> str:
    """LIKE 패턴 인젝션 방지를 위해 와일드카드(\\, %, _)를 이스케이프한다."""
    return (
        keyword.replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")
    )


async def get_project_details(project_id: int, requester_id: int):
    """
    [도구 설명] 프로젝트 기본 정보 및 소속 멤버, 인터뷰 답변을 조회합니다.
    사용: 프로젝트의 목표나 소속 인원을 파악할 때 사용.
    (요청자가 해당 프로젝트의 멤버일 때만 접근 가능)
    """
    async with get_db_connection() as conn:
        if not await is_project_member(conn, requester_id, project_id):
            raise AuthorizationError(
                f"요청자(member {requester_id})는 프로젝트 {project_id}에 접근할 권한이 없습니다."
            )

        project_query = "SELECT id, project_name, description, created_by, created_at FROM project WHERE id = $1"
        project_row = await conn.fetchrow(project_query, project_id)

        if not project_row:
            return None

        answers_query = "SELECT question_text, answer_text, sort_order FROM project_interview_answer WHERE project_id = $1 ORDER BY sort_order"
        answers = await conn.fetch(answers_query, project_id)

        members_query = "SELECT member_id, role, joined_at FROM project_member WHERE project_id = $1"
        members = await conn.fetch(members_query, project_id)

        return {
            "project": dict(project_row),
            "members": [dict(m) for m in members],
            "interview_answers": [dict(ans) for ans in answers]
        }


# 챗봇에 넘길 회의 목록 상한. 프롬프트에 통째로 들어가므로 무한정 줄 수 없다.
MEETING_LIST_LIMIT = 30


async def list_meetings(project_id: int, requester_id: int):
    """
    [도구 설명] 프로젝트의 회의 목록을 최근 순으로 조회합니다. 회의 ID, 제목, 시작 시각, 진행 상태를 줍니다.
    사용: "지난주에 무슨 회의 했지?" 처럼 회의를 찾을 때, 또는 get_meeting_info 에 넘길 meeting_id 를 알아낼 때.
    (요청자가 해당 프로젝트의 멤버일 때만 접근 가능)
    """
    async with get_db_connection() as conn:
        if not await is_project_member(conn, requester_id, project_id):
            raise AuthorizationError(
                f"요청자(member {requester_id})는 프로젝트 {project_id}에 접근할 권한이 없습니다."
            )

        # 취소된 회의도 준다 — "그 회의 취소됐나요?" 에 답하려면 알아야 한다. 대신 상태를
        # 함께 줘서 모델이 구분하게 한다.
        # 상태는 DB 에서 판정한다. 날짜만 주면 모델이 "끝났나요?" 를 틀리게 답하고,
        # '예정' 과 '진행중' 을 한 값으로 묶으면 미래 회의를 진행중이라고 한다(실측).
        # now() 는 DB 시계다 — AI 서버 시계와 어긋날 여지를 없앤다.
        query = """
            SELECT id, title, start_at,
                   CASE
                       WHEN canceled_at IS NOT NULL THEN '취소됨'
                       WHEN ended_at    IS NOT NULL THEN '종료됨'
                       WHEN start_at    >  now()    THEN '예정'
                       ELSE '진행중'
                   END AS status
            FROM meeting
            WHERE project_id = $1
            ORDER BY start_at DESC
            LIMIT $2
        """
        rows = await conn.fetch(query, project_id, MEETING_LIST_LIMIT)
        return [
            {
                "meeting_id": r["id"],
                "title": r["title"],
                "start_at": r["start_at"],
                "status": r["status"],
            }
            for r in rows
        ]


async def get_meeting_info(meeting_id: int, requester_id: int):
    """
    [도구 설명] 특정 회의의 기본 정보 및 세부 식순(Session), 목표 정보를 조회합니다.
    사용: 과거 회의에서 어떤 주제들이 논의되었는지 확인할 때 사용.
    (요청자가 회의가 속한 프로젝트의 멤버일 때만 접근 가능)
    """
    async with get_db_connection() as conn:
        meeting_query = "SELECT id, project_id, title, start_at, created_at FROM meeting WHERE id = $1"
        meeting_row = await conn.fetchrow(meeting_query, meeting_id)

        if not meeting_row:
            return None

        if not await is_project_member(conn, requester_id, meeting_row["project_id"]):
            raise AuthorizationError(
                f"요청자(member {requester_id})는 회의 {meeting_id}(프로젝트 {meeting_row['project_id']})에 접근할 권한이 없습니다."
            )

        sessions_query = "SELECT id, topic, duration_minutes FROM meeting_session WHERE meeting_id = $1"
        sessions = await conn.fetch(sessions_query, meeting_id)

        # 세션 목표(session_goal) 조회
        session_goals = {}
        if sessions:
            session_ids = [s['id'] for s in sessions]
            goals_query = "SELECT session_id, goal, goal_order FROM session_goal WHERE session_id = ANY($1::bigint[]) ORDER BY goal_order"
            goals = await conn.fetch(goals_query, session_ids)
            for g in goals:
                sid = g['session_id']
                if sid not in session_goals:
                    session_goals[sid] = []
                session_goals[sid].append(dict(g))

        session_list = []
        for s in sessions:
            s_dict = dict(s)
            s_dict['goals'] = session_goals.get(s['id'], [])
            session_list.append(s_dict)

        return {
            "meeting": dict(meeting_row),
            "sessions": session_list
        }


async def search_documents(project_id: int, keyword: str, requester_id: int):
    """
    [도구 설명] 특정 프로젝트 내 문서(기획서, 아카이브 등) 중 키워드가 포함된 문서 목록(ID, 제목, 분류)을 검색합니다.
    사용: 회의록이나 기획서 등에서 특정 단어가 포함된 문서를 찾을 때 사용.
    본문 전체가 필요하면 get_document_content로 별도 조회해야 합니다.
    (요청자가 해당 프로젝트의 멤버일 때만 접근 가능)
    """
    async with get_db_connection() as conn:
        if not await is_project_member(conn, requester_id, project_id):
            raise AuthorizationError(
                f"요청자(member {requester_id})는 프로젝트 {project_id}에 접근할 권한이 없습니다."
            )

        search_pattern = f"%{_escape_like(keyword)}%"
        query = r"""
            SELECT id, category, title
            FROM documents
            WHERE project_id = $1
              AND deleted_at IS NULL
              AND (title ILIKE $2 ESCAPE '\' OR content ILIKE $2 ESCAPE '\')
            ORDER BY created_at DESC
            LIMIT 20
        """
        rows = await conn.fetch(query, project_id, search_pattern)
        return [dict(row) for row in rows]


async def get_document_content(document_id: str, requester_id: int):
    """
    [도구 설명] 특정 문서(UUID)의 전체 내용을 DB에서 가져옵니다.
    사용: search_documents 등으로 알아낸 문서의 전체 내용을 읽고 요약/분석할 때 사용.
    (요청자가 문서가 속한 프로젝트의 멤버일 때만 본문 접근 가능)
    """
    async with get_db_connection() as conn:
        try:
            query = "SELECT id, project_id, category, title, content, author_id, created_at FROM documents WHERE id = $1::uuid AND deleted_at IS NULL"
            row = await conn.fetchrow(query, document_id)
        except Exception as e:
            # 잘못된 UUID 형식 등
            print(f"문서 조회 오류: {e}")
            return None

        if not row:
            return None

        if not await is_project_member(conn, requester_id, row["project_id"]):
            raise AuthorizationError(
                f"요청자(member {requester_id})는 문서 {document_id}(프로젝트 {row['project_id']})의 본문에 접근할 권한이 없습니다."
            )

        return dict(row)


# 최종 회의록이 저장되는 분류. 백엔드가 final-summary 결과를 이 분류로 넣는다.
MEETING_NOTE_CATEGORY = "MEETING_NOTE"


async def fetch_latest_meeting_note(conn, project_id: int):
    """
    프로젝트의 가장 최근 최종 회의록을 가져온다. (문서 갱신 제안의 근거)

    meeting_minutes 테이블이 아니라 documents 를 본다 — 백엔드가 최종 회의록을
    documents(category=MEETING_NOTE)로 저장하고, meeting_minutes 는 앱이 아직
    행을 만들지 않는다.
    """
    query = """
        SELECT id, title, content, created_at
        FROM documents
        WHERE project_id = $1 AND category = $2 AND deleted_at IS NULL
        ORDER BY created_at DESC
        LIMIT 1
    """
    return await conn.fetchrow(query, project_id, MEETING_NOTE_CATEGORY)


async def fetch_revisable_documents(conn, project_id: int):
    """
    갱신 제안 대상 문서를 본문과 함께 가져온다.

    회의록(MEETING_NOTE)은 제외한다. 지난 회의의 기록이라 회의 결정에 맞춰 고칠 대상이
    아니고, 근거로 쓰는 최종 회의록 자신이 대상에 섞이는 것도 막아야 한다.
    """
    query = """
        SELECT id, category, title, content, author_id, updated_at
        FROM documents
        WHERE project_id = $1 AND category <> $2 AND deleted_at IS NULL
        ORDER BY created_at
    """
    return await conn.fetch(query, project_id, MEETING_NOTE_CATEGORY)


# =========================================================
# RAG (pgvector) 지원 쿼리 — document_chunks
#   문서 1건이 조각 N건으로 들어간다. 자르는 규칙은 rag/chunking.py 참고.
# =========================================================

async def fetch_stale_documents(conn, project_id: int):
    """
    조각이 아직 없거나(신규), 마지막 조각 생성 이후 본문이 수정된(updated_at 증가) 문서만
    본문과 함께 가져온다. 변경분이 없으면 빈 목록이라 불필요한 본문 전송/임베딩을 피한다.

    LEFT JOIN 이 아니라 NOT EXISTS 다 — 문서당 조각이 여러 행이라 조인하면 같은 문서가
    조각 수만큼 중복돼 나온다.
    """
    query = """
        SELECT d.id, d.category, d.title, d.content, d.updated_at
        FROM documents d
        WHERE d.project_id = $1
          AND d.deleted_at IS NULL
          AND NOT EXISTS (
              SELECT 1 FROM document_chunks c
              WHERE c.document_id = d.id
                AND c.source_updated_at >= d.updated_at
          )
    """
    return await conn.fetch(query, project_id)


async def delete_orphan_chunks(conn, project_id: int) -> int:
    """
    원본 문서가 삭제된 조각을 지운다. 반환값은 지운 조각 수.

    document_chunks 는 documents 로 FK 를 걸지 않아(백엔드 스키마 의존 회피)
    문서를 지워도 조각이 남는다. 검색은 documents 조인이라 결과엔 안 나오지만,
    남겨두면 테이블만 계속 커지므로 동기화 때마다 여기서 청소한다.

    soft delete(deleted_at)된 문서의 조각도 지운다 — 복구되면 다음 동기화 때
    stale 로 잡혀 다시 임베딩된다.
    """
    result = await conn.execute(
        """
        DELETE FROM document_chunks c
        WHERE c.project_id = $1
          AND NOT EXISTS (
              SELECT 1 FROM documents d
              WHERE d.id = c.document_id AND d.deleted_at IS NULL
          )
        """,
        project_id,
    )
    # asyncpg 는 "DELETE <n>" 문자열을 돌려준다.
    return int(result.split()[-1])


async def replace_document_chunks(conn, document_id, project_id: int, source_updated_at, chunks: list[dict]):
    """
    한 문서의 조각을 통째로 교체한다. chunks 원소는 {"heading", "content", "vector_literal"}.

    upsert 가 아니라 delete + insert 인 이유: 문서를 고치면 조각 수가 3개→2개로 줄 수도 있고,
    upsert 로는 남는 1개를 지울 방법이 없다. 한 트랜잭션으로 묶어 중간 상태가 검색되지 않게 한다.
    """
    async with conn.transaction():
        await conn.execute("DELETE FROM document_chunks WHERE document_id = $1", document_id)
        if not chunks:
            return
        await conn.executemany(
            """
            INSERT INTO document_chunks
                (document_id, chunk_index, project_id, heading, content,
                 source_updated_at, embedding, embedded_at)
            VALUES ($1, $2, $3, $4, $5, $6, $7::vector, now())
            """,
            [
                (document_id, i, project_id, c["heading"], c["content"],
                 source_updated_at, c["vector_literal"])
                for i, c in enumerate(chunks)
            ],
        )


async def vector_search_chunks(
    conn, project_id: int, query_vector_literal: str, top_k: int, max_distance: float
):
    """
    프로젝트 내 문서·회의록 조각을 코사인 유사도로 검색해 가까운 순 top_k개를 반환한다.
    반환 행: {"source"('document'|'minutes'), "source_id", "heading", "content",
             "title", "category", "distance"}

    source_id 는 문서면 documents.id(UUID), 회의록이면 meeting_id 다 — 출처 링크의
    URL 이 서로 다르기 때문에 종류(source)를 함께 돌려준다.

    max_distance 보다 먼 조각은 아예 후보에서 뺀다(절대 바닥). 상대 창 필터는 거리 값이
    있어야 계산되므로 호출자(retrieval.py)가 이 결과를 받아서 한 번 더 거른다.

    본문은 조각에 저장된 것을 쓴다(원문 어디를 잘랐는지 추적하지 않아 되살릴 수 없다).
    제목·분류는 원본 테이블 조인으로 가져와 항상 최신을 쓴다.
    """
    query = """
        SELECT 'document' AS source, c.document_id::text AS source_id,
               c.heading, c.content, d.title, d.category,
               (c.embedding <=> $2::vector) AS distance
        FROM document_chunks c
        JOIN documents d ON d.id = c.document_id AND d.deleted_at IS NULL
        WHERE c.project_id = $1
          AND (c.embedding <=> $2::vector) <= $4
        UNION ALL
        SELECT 'minutes', c.meeting_id::text,
               c.heading, c.content, mm.title, '회의록',
               (c.embedding <=> $2::vector)
        FROM minutes_chunks c
        JOIN meeting_minutes mm ON mm.meeting_id = c.meeting_id
        WHERE c.project_id = $1
          AND (c.embedding <=> $2::vector) <= $4
        ORDER BY distance
        LIMIT $3
    """
    rows = await conn.fetch(query, project_id, query_vector_literal, top_k, max_distance)
    return [dict(r) for r in rows]


async def fetch_document_paths(conn, document_ids: list[str]) -> dict[str, str]:
    """
    문서들의 폴더 경로를 한 번에 계산한다. 반환: {문서ID: "상위폴더 > 하위폴더"}.
    폴더에 속하지 않은 최상위 문서는 결과에 없다 — 호출자가 빈 값으로 취급하면 된다.

    "이 문서 어디 있어?" 에 답하려면 경로가 프롬프트에 있어야 한다. 조각 전체가 아니라
    검색에 뽑힌 문서들만 대상이라, 재귀 CTE 로 부모를 거슬러 올라가도 비용이 미미하다.
    """
    if not document_ids:
        return {}
    query = """
        WITH RECURSIVE up AS (
            SELECT d.id AS document_id, f.parent_id, f.name::text AS path
            FROM documents d
            JOIN folders f ON f.id = d.folder_id
            WHERE d.id = ANY($1::uuid[])
            UNION ALL
            SELECT u.document_id, f.parent_id, f.name || ' > ' || u.path
            FROM folders f
            JOIN up u ON f.id = u.parent_id
        )
        SELECT document_id, path FROM up WHERE parent_id IS NULL
    """
    rows = await conn.fetch(query, document_ids)
    return {str(r["document_id"]): r["path"] for r in rows}


# =========================================================
# RAG 회의록(minutes_chunks) 동기화 쿼리 — document_chunks 와 규칙이 같다.
#   회의록은 documents 가 아니라 meeting_minutes(회의당 1건)에 저장되므로 따로 다룬다.
# =========================================================

async def fetch_stale_minutes(conn, project_id: int):
    """
    조각이 아직 없거나 본문이 수정된 회의록을 가져온다.
    meeting_minutes 에는 project_id 가 없어 meeting 을 조인해 거른다.
    """
    query = """
        SELECT mm.meeting_id, mm.title, mm.content, mm.updated_at
        FROM meeting_minutes mm
        JOIN meeting m ON m.id = mm.meeting_id
        WHERE m.project_id = $1
          AND NOT EXISTS (
              SELECT 1 FROM minutes_chunks c
              WHERE c.meeting_id = mm.meeting_id
                AND c.source_updated_at >= mm.updated_at
          )
    """
    return await conn.fetch(query, project_id)


async def delete_orphan_minutes_chunks(conn, project_id: int) -> int:
    """원본 회의록이 삭제된 조각을 지운다. 반환값은 지운 조각 수."""
    result = await conn.execute(
        """
        DELETE FROM minutes_chunks c
        WHERE c.project_id = $1
          AND NOT EXISTS (SELECT 1 FROM meeting_minutes mm WHERE mm.meeting_id = c.meeting_id)
        """,
        project_id,
    )
    return int(result.split()[-1])


async def replace_minutes_chunks(conn, meeting_id: int, project_id: int, source_updated_at, chunks: list[dict]):
    """한 회의록의 조각을 통째로 교체한다. delete+insert 인 이유는 replace_document_chunks 참고."""
    async with conn.transaction():
        await conn.execute("DELETE FROM minutes_chunks WHERE meeting_id = $1", meeting_id)
        if not chunks:
            return
        await conn.executemany(
            """
            INSERT INTO minutes_chunks
                (meeting_id, chunk_index, project_id, heading, content,
                 source_updated_at, embedding, embedded_at)
            VALUES ($1, $2, $3, $4, $5, $6, $7::vector, now())
            """,
            [
                (meeting_id, i, project_id, c["heading"], c["content"],
                 source_updated_at, c["vector_literal"])
                for i, c in enumerate(chunks)
            ],
        )
