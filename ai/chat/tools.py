"""
챗봇이 쓰는 Function Calling 도구 정의와 실행.

모든 도구는 요청자(member_id)의 프로젝트 멤버십을 강제 검증한다.
get_member_info(이메일 등 개인정보 조회) 도구는 개인정보 보호를 위해 넣지 않았다.
"""
import json
import logging

from rag import queries, retrieval
from rag.queries import AuthorizationError

logger = logging.getLogger("chat.tools")

# 의미 검색 도구의 이름. 출처 누적이 필요해 다른 도구들과 실행 경로가 다르다.
SEMANTIC_SEARCH = "search_documents_semantic"

TOOLS_SCHEMA = [
    {
        "type": "function",
        "function": {
            "name": SEMANTIC_SEARCH,
            "description": (
                "프로젝트 문서(회의록·기획서 등)에서 질문과 의미가 가까운 부분을 찾아 "
                "본문 조각과 출처(문서 제목 > 절 제목)를 반환합니다. "
                "키워드가 글자 그대로 없어도 찾으므로 **문서 내용에 관한 질문에는 이 도구를 먼저 쓰세요.** "
                "각 조각에는 [번호]가 붙어 있고, 답변에서 그 번호로 근거를 표시해야 합니다."
            ),
            "parameters": {
                "type": "object",
                "properties": {
                    "project_id": {"type": "integer", "description": "프로젝트 고유 ID"},
                    "query": {
                        "type": "string",
                        "description": "찾고 싶은 내용. 사용자 질문을 그대로 넣어도 된다.",
                    },
                },
                "required": ["project_id", "query"]
            }
        }
    },
    {
        "type": "function",
        "function": {
            "name": "get_project_details",
            "description": (
                "프로젝트의 이름·설명·소속 멤버 명단·초기 인터뷰 답변만 조회합니다. "
                "**회의에서 정한 것, 할 일, 담당자, 일정은 이 도구에 들어 있지 않습니다** — "
                f"그런 질문은 {SEMANTIC_SEARCH} 를 쓰세요."
            ),
            "parameters": {
                "type": "object",
                "properties": {
                    "project_id": {"type": "integer", "description": "프로젝트 고유 ID"}
                },
                "required": ["project_id"]
            }
        }
    },
    {
        "type": "function",
        "function": {
            "name": "get_meeting_info",
            "description": "특정 회의의 기본 정보 및 세부 식순(Session), 목표 정보를 종합 조회합니다.",
            "parameters": {
                "type": "object",
                "properties": {
                    "meeting_id": {"type": "integer", "description": "회의 고유 ID"}
                },
                "required": ["meeting_id"]
            }
        }
    },
    {
        "type": "function",
        "function": {
            "name": "search_documents",
            "description": (
                "키워드가 **글자 그대로** 포함된 문서 목록(ID, 제목, 분류)을 반환합니다. 본문은 없습니다. "
                f"내용을 찾을 때는 {SEMANTIC_SEARCH} 를 먼저 쓰고, 이 도구는 "
                "'제목에 특정 단어가 든 문서를 전부 나열' 하는 것처럼 정확한 문자열 일치가 필요할 때만 쓰세요."
            ),
            "parameters": {
                "type": "object",
                "properties": {
                    "project_id": {"type": "integer", "description": "프로젝트 고유 ID"},
                    "keyword": {"type": "string", "description": "검색할 키워드"}
                },
                "required": ["project_id", "keyword"]
            }
        }
    },
    {
        "type": "function",
        "function": {
            "name": "get_document_content",
            "description": "특정 문서(UUID)의 전체 내용을 가져옵니다. search_documents로 알아낸 문서의 본문을 상세히 읽어볼 때 사용합니다.",
            "parameters": {
                "type": "object",
                "properties": {
                    "document_id": {"type": "string", "description": "문서의 고유 UUID 문자열"}
                },
                "required": ["document_id"]
            }
        }
    }
]

AVAILABLE_TOOLS = {
    "get_project_details": queries.get_project_details,
    "get_meeting_info": queries.get_meeting_info,
    "search_documents": queries.search_documents,
    "get_document_content": queries.get_document_content,
}


async def execute_tool(
    func_name: str,
    raw_arguments: str,
    member_id: int,
    project_id: int,
    sources: list | None = None,
) -> str:
    """
    LLM이 요청한 도구를 인가 검증과 함께 실행하고, 결과를 문자열로 직렬화해 반환한다.

    - LLM이 지정한 project_id는 신뢰하지 않고, 인증된 세션의 project_id로 강제 치환한다.
    - 요청자(member_id)는 requester_id로 주입되어 각 도구에서 멤버십이 검증된다.

    sources 는 의미 검색이 찾은 출처를 누적할 리스트다. 호출자(chat/service.py)가 소유하고
    응답에 실어 내린다. LLM 에게는 [번호]만 보이고 documentId 는 이 리스트에만 남는다.
    """
    try:
        func_args = json.loads(raw_arguments)
    except (json.JSONDecodeError, TypeError) as e:
        print(f"   -> [도구 인자 파싱 실패] {func_name}: {e}")
        return f"Error: invalid arguments for {func_name}."

    print(f"   - 실행 도구: {func_name}, 파라미터(원본): {func_args}")

    if func_name == SEMANTIC_SEARCH:
        return await _run_semantic_search(func_args, member_id, project_id, sources)

    if func_name not in AVAILABLE_TOOLS:
        print(f"   -> [도구 없음] {func_name}")
        return f"Error: Tool {func_name} not found."

    # LLM이 넘긴 project_id는 무시하고, 인증된 세션의 project_id로 강제 치환한다.
    if "project_id" in func_args:
        func_args["project_id"] = project_id

    func_to_call = AVAILABLE_TOOLS[func_name]
    try:
        func_result = await func_to_call(requester_id=member_id, **func_args)
        # datetime 등을 직렬화하기 위해 default=str 설정
        func_result_str = json.dumps(func_result, default=str, ensure_ascii=False)
        print(f"   -> [도구 실행 성공] 데이터 크기: {len(func_result_str)} bytes")
        return func_result_str
    except AuthorizationError as e:
        # 인가 실패는 LLM에게 명확히 알려 사용자에게 정중히 안내하도록 한다. (내부 상세는 로그로만)
        logger.warning("도구 인가 거부: %s", e)
        print(f"   -> [도구 인가 거부] {func_name}")
        return "Error: 요청자에게 해당 데이터에 대한 접근 권한이 없습니다. 사용자에게 접근 권한이 없다고 안내하세요."
    except TypeError as e:
        # 잘못된 인자 조합(LLM이 잘못된 파라미터를 넘긴 경우)
        print(f"   -> [도구 인자 오류] {func_name}: {e}")
        return f"Error: invalid arguments for {func_name}."
    except Exception as e:
        logger.exception("도구 실행 실패: %s", func_name)
        print(f"   -> [도구 실행 실패] {e}")
        return f"Error executing {func_name}."


async def _run_semantic_search(
    func_args: dict, member_id: int, project_id: int, sources: list | None
) -> str:
    """
    의미 검색. 다른 도구들과 달리 JSON 이 아니라 **번호가 붙은 텍스트**를 돌려준다.

    JSON 으로 주면 모델이 documentId 를 답변에 옮겨 적으려 하고 UUID 를 틀린다. 번호만
    보여주고, 번호 → documentId 는 sources 에 남겨 호출자가 링크를 만들게 한다.
    """
    query = str(func_args.get("query") or "").strip()
    if not query:
        return "Error: query 가 비어 있습니다."

    try:
        # project_id 는 LLM 이 넘긴 값을 쓰지 않는다. 세션 값으로 검색한다.
        chunks = await retrieval.retrieve_context(query, project_id, member_id)
    except AuthorizationError as e:
        logger.warning("의미 검색 인가 거부: %s", e)
        print("   -> [도구 인가 거부] 의미 검색")
        return "Error: 요청자에게 해당 데이터에 대한 접근 권한이 없습니다. 사용자에게 접근 권한이 없다고 안내하세요."
    except Exception as e:
        logger.exception("의미 검색 실패")
        print(f"   -> [도구 실행 실패] {e}")
        return f"Error executing {SEMANTIC_SEARCH}."

    if not chunks:
        print("   -> [의미 검색] 결과 0건")
        return "관련된 문서 내용을 찾지 못했습니다. 추측하지 말고 자료가 없다고 안내하세요."

    # 대화 중 여러 번 호출될 수 있다. 이미 붙인 개수 다음 번호부터 이어 붙인다.
    start = len(sources) + 1 if sources is not None else 1
    if sources is not None:
        for i, c in enumerate(chunks, start):
            sources.append({
                "index": i,
                "documentId": c["documentId"],
                "title": c["title"],
                "heading": c["heading"],
            })

    print(f"   -> [의미 검색 성공] 조각 {len(chunks)}개 (번호 {start}~{start + len(chunks) - 1})")
    return retrieval.format_context(chunks, start_index=start)
