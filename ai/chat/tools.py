"""
챗봇이 쓰는 Function Calling 도구 정의와 실행.

모든 도구는 요청자(member_id)의 프로젝트 멤버십을 강제 검증한다.
get_member_info(이메일 등 개인정보 조회) 도구는 개인정보 보호를 위해 넣지 않았다.
"""
import json
import logging

from rag import queries
from rag.queries import AuthorizationError

logger = logging.getLogger("chat.tools")

TOOLS_SCHEMA = [
    {
        "type": "function",
        "function": {
            "name": "get_project_details",
            "description": "프로젝트 기본 정보 및 소속 멤버, 인터뷰 답변을 조회합니다.",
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
            "description": "특정 프로젝트 내 사내 문서(기획서 등) 중 키워드가 포함된 문서를 검색하여 목록(ID, 제목, 분류)을 반환합니다. 본문은 포함되지 않으며, 본문이 필요하면 get_document_content를 사용하세요.",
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


async def execute_tool(func_name: str, raw_arguments: str, member_id: int, project_id: int) -> str:
    """
    LLM이 요청한 도구를 인가 검증과 함께 실행하고, 결과를 문자열로 직렬화해 반환한다.

    - LLM이 지정한 project_id는 신뢰하지 않고, 인증된 세션의 project_id로 강제 치환한다.
    - 요청자(member_id)는 requester_id로 주입되어 각 도구에서 멤버십이 검증된다.
    """
    try:
        func_args = json.loads(raw_arguments)
    except (json.JSONDecodeError, TypeError) as e:
        print(f"   -> [도구 인자 파싱 실패] {func_name}: {e}")
        return f"Error: invalid arguments for {func_name}."

    print(f"   - 실행 도구: {func_name}, 파라미터(원본): {func_args}")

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
