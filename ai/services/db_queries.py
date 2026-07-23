from core.database import get_db_connection

async def get_member_info(member_id: int):
    """
    [도구 설명] 특정 회원의 기본 정보를 DB에서 직접 조회합니다.
    사용: 회원의 이메일이나 이름 등을 확인할 때 사용.
    """
    async with get_db_connection() as conn:
        query = "SELECT id, provider, oauth_id, email, name, created_at FROM member WHERE id = $1"
        row = await conn.fetchrow(query, member_id)
        return dict(row) if row else None

async def get_project_details(project_id: int):
    """
    [도구 설명] 프로젝트 기본 정보 및 소속 멤버, 인터뷰 답변을 조회합니다.
    사용: 프로젝트의 목표나 소속 인원을 파악할 때 사용.
    """
    async with get_db_connection() as conn:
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

async def get_meeting_info(meeting_id: int):
    """
    [도구 설명] 특정 회의의 기본 정보 및 세부 식순(Session), 목표 정보를 조회합니다.
    사용: 과거 회의에서 어떤 주제들이 논의되었는지 확인할 때 사용.
    """
    async with get_db_connection() as conn:
        meeting_query = "SELECT id, project_id, title, start_at, created_at FROM meeting WHERE id = $1"
        meeting_row = await conn.fetchrow(meeting_query, meeting_id)
        
        if not meeting_row:
            return None
            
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

async def search_documents(project_id: int, keyword: str):
    """
    [도구 설명] 특정 프로젝트 내 문서(기획서, 아카이브 등) 중 키워드가 포함된 문서를 검색합니다.
    사용: 회의록이나 기획서 등에서 특정 단어를 찾을 때 사용.
    """
    async with get_db_connection() as conn:
        search_pattern = f"%{keyword}%"
        query = """
            SELECT id, category, title, content, author_id, created_at 
            FROM documents 
            WHERE project_id = $1 AND (title ILIKE $2 OR content ILIKE $2)
        """
        rows = await conn.fetch(query, project_id, search_pattern)
        return [dict(row) for row in rows]
