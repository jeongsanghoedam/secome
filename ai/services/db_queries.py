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
