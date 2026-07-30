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

        answers_query = "SELECT question_key, answer_text, sort_order FROM project_interview_answer WHERE project_id = $1 ORDER BY sort_order"
        answers = await conn.fetch(answers_query, project_id)

        members_query = "SELECT member_id, role, joined_at FROM project_member WHERE project_id = $1"
        members = await conn.fetch(members_query, project_id)

        return {
            "project": dict(project_row),
            "members": [dict(m) for m in members],
            "interview_answers": [dict(ans) for ans in answers]
        }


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
            query = "SELECT id, project_id, category, title, content, author_id, created_at FROM documents WHERE id = $1::uuid"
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
        WHERE project_id = $1 AND category = $2
        ORDER BY created_at DESC
        LIMIT 1
    """
    return await conn.fetchrow(query, project_id, MEETING_NOTE_CATEGORY)


async def fetch_all_documents(conn, project_id: int):
    """
    프로젝트의 모든 문서를 본문과 함께 가져온다. (최종 회의록 생성의 참고 자료)

    회의록(MEETING_NOTE)도 포함한다 — 지난 회의의 결정을 이어서 쓰기 위해서다.
    다만 이번 회의의 결정과 섞이면 안 되므로, 프롬프트에서 분류를 함께 알려주고
    '지난 기록'임을 명시한다. (meetings/prompts/final_summary.py 참고)
    """
    query = """
        SELECT id, category, title, content, updated_at
        FROM documents
        WHERE project_id = $1
        ORDER BY created_at
    """
    return await conn.fetch(query, project_id)


async def fetch_revisable_documents(conn, project_id: int):
    """
    갱신 제안 대상 문서를 본문과 함께 가져온다.

    회의록(MEETING_NOTE)은 제외한다. 지난 회의의 기록이라 회의 결정에 맞춰 고칠 대상이
    아니고, 근거로 쓰는 최종 회의록 자신이 대상에 섞이는 것도 막아야 한다.
    """
    query = """
        SELECT id, category, title, content, author_id, updated_at
        FROM documents
        WHERE project_id = $1 AND category <> $2
        ORDER BY created_at
    """
    return await conn.fetch(query, project_id, MEETING_NOTE_CATEGORY)


# =========================================================
# RAG (pgvector) 지원 쿼리
# =========================================================

async def fetch_stale_documents(conn, project_id: int):
    """
    임베딩이 아직 없거나(신규), 마지막 임베딩 이후 본문이 수정된(updated_at 증가) 문서만
    본문과 함께 가져온다. 변경분이 없으면 빈 목록을 반환하므로 불필요한 본문 전송/임베딩을 피한다.
    """
    query = """
        SELECT d.id, d.category, d.title, d.content, d.updated_at
        FROM documents d
        LEFT JOIN document_embeddings e ON e.document_id = d.id
        WHERE d.project_id = $1
          AND (e.document_id IS NULL OR d.updated_at > e.source_updated_at)
    """
    return await conn.fetch(query, project_id)


async def upsert_document_embedding(conn, document_id, project_id: int, source_updated_at, vector_literal: str):
    """문서 임베딩을 삽입/갱신한다. vector_literal은 '[0.1,0.2,...]' 형태의 문자열."""
    await conn.execute(
        """
        INSERT INTO document_embeddings (document_id, project_id, source_updated_at, embedding, embedded_at)
        VALUES ($1, $2, $3, $4::vector, now())
        ON CONFLICT (document_id)
        DO UPDATE SET source_updated_at = EXCLUDED.source_updated_at,
                      embedding         = EXCLUDED.embedding,
                      project_id        = EXCLUDED.project_id,
                      embedded_at       = now()
        """,
        document_id, project_id, source_updated_at, vector_literal,
    )


async def vector_search_documents(conn, project_id: int, query_vector_literal: str, top_k: int):
    """
    프로젝트 내 문서를 코사인 유사도로 검색해 상위 top_k개의 본문을 반환한다.
    (임베딩 테이블과 documents를 조인해 최신 본문/제목을 함께 돌려준다.)
    """
    query = """
        SELECT d.id, d.category, d.title, d.content,
               (e.embedding <=> $2::vector) AS distance
        FROM document_embeddings e
        JOIN documents d ON d.id = e.document_id
        WHERE e.project_id = $1
        ORDER BY e.embedding <=> $2::vector
        LIMIT $3
    """
    rows = await conn.fetch(query, project_id, query_vector_literal, top_k)
    return [dict(r) for r in rows]
