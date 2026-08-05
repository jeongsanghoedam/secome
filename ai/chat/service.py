"""
실시간 챗봇 (gpt-4.1-mini + Function Calling).

의미 검색(RAG)은 **LLM 호출 전에 여기서 먼저 돌린다.** 찾은 조각을 시스템 프롬프트에
실어 보내므로, 모델이 DB 를 안 보고 프로젝트 사실을 단언하는 일이 구조적으로 불가능하다.
나머지 도구는 Function Calling 루프로 남는다 — 정의·실행은 chat/tools.py 가 담당한다.

응답은 마크다운 문자열 하나(summary)뿐이다. 출처는 **답변 안에 마크다운 링크로 박아** 보낸다.

모델에게는 [1], [2] 같은 짧은 번호만 쓰게 하고, 링크 치환은 link_citations() 가 한다.
모델이 직접 URL 을 쓰게 하면 36자짜리 UUID 를 옮겨 적다가 한 글자씩 틀린다 — 번호는
짧아서 안 틀리고, 서버가 바꾸면 100% 정확하다.
"""
import logging
import re

import httpx
from fastapi import HTTPException

from chat.prompts import system as system_prompt
from chat.tools import TOOLS_SCHEMA, execute_tool
from core.config import CHAT_MODEL, CHAT_MAX_TOKENS, CHAT_TEMPERATURE
from llm.client import CHAT_TIMEOUT_SECONDS, CHAT_URL, GMS_HEADERS
from rag import retrieval
from rag.queries import AuthorizationError

logger = logging.getLogger("chat.service")

# 도구 호출 핑퐁 상한. 넘기면 504 로 끊는다.
MAX_TOOL_TURNS = 5

# 출처 링크 경로. 프론트 라우팅이 바뀌면 여기만 고치면 된다.
DOCUMENT_URL = "projects/{project_id}/documents/{document_id}"
MINUTES_URL = "projects/{project_id}/minutes/{meeting_id}"

# 답변에 박힌 인용 표시. `[1]` 또는 `[1][3]` 처럼 붙어 나오는 것을 한 덩어리로 잡는다.
_CITATION_RUN = re.compile(r"(?:\[\d+\])+")
_CITATION_NUM = re.compile(r"\[(\d+)\]")


async def run_agentic_chat(
    user_prompt: str,
    member_id: int = None,
    project_id: int = None,
) -> dict:
    """
    RAG 선조회 + Function Calling 질의응답. (gpt-4.1-mini)

    **의미 검색은 LLM 에게 맡기지 않고 여기서 먼저 돌린다.** 찾은 조각을 시스템 프롬프트에
    실어 첫 호출부터 함께 보낸다. 그래서 모델이 DB 를 안 보고 답하는 경로가 아예 없다.

    나머지 도구(회의 목록·식순·프로젝트 정보 등)는 그대로 Function Calling 으로 남는다 —
    필요한 질문에만 쓰이면 되고, 모든 요청에 미리 붙일 이유가 없다.

    member_id와 project_id가 모두 주어졌을 때만 DB 접근이 활성화된다.
    """
    print(f"\n▶️ [챗봇(mini) 연산 시작] 입력 프롬프트: {user_prompt}")

    # 인증된 요청 컨텍스트가 있을 때만 DB(검색·도구)를 활성화한다.
    tools_enabled = member_id is not None and project_id is not None

    # 의미 검색이 찾은 조각. 답변의 [번호] 를 문서 링크로 바꾸는 데 쓴다. 응답엔 안 나간다.
    found: list[dict] = []
    rag_context = ""

    if tools_enabled:
        try:
            found = await retrieval.retrieve_context(user_prompt, project_id, member_id)
            rag_context = retrieval.format_context(found)
            print(f"🔎 [RAG 선조회] 조각 {len(found)}개")
        except AuthorizationError as e:
            # 프로젝트 멤버가 아니다. 다른 도구도 전부 같은 이유로 막히므로 아예 끈다.
            logger.warning("챗봇 인가 거부: %s", e)
            print("🚫 [RAG 선조회] 인가 거부 — 도구 비활성화")
            tools_enabled = False
            found = []
            rag_context = (
                "(요청자에게 이 프로젝트의 데이터에 접근할 권한이 없습니다. "
                "자료를 보여주지 말고, 접근 권한이 없다고 정중히 안내하세요.)"
            )
        except Exception:
            # 검색이 깨져도 대화는 되게 둔다. 프로젝트 자료 없이 일반 지식으로만 답한다.
            logger.exception("RAG 선조회 실패 — 자료 없이 진행 (project=%s)", project_id)
            print("⚠️ [RAG 선조회 실패] 자료 없이 진행")
            found = []
            rag_context = "(문서 검색에 실패했습니다. 프로젝트 자료를 인용하지 마세요.)"

    system_content = system_prompt.build(
        member_id=member_id,
        project_id=project_id,
        tools_enabled=tools_enabled,
        rag_context=rag_context,
    )

    messages = [
        {"role": "system", "content": system_content},
        {"role": "user", "content": user_prompt},
    ]

    async with httpx.AsyncClient(timeout=CHAT_TIMEOUT_SECONDS) as client:
        for attempt in range(MAX_TOOL_TURNS):
            payload = {
                "model": CHAT_MODEL,
                "messages": messages,
                "max_tokens": CHAT_MAX_TOKENS,
                "temperature": CHAT_TEMPERATURE,
            }
            if tools_enabled:
                payload["tools"] = TOOLS_SCHEMA
                # 의미 검색은 이미 끝났고 결과가 프롬프트에 들어 있다. 남은 도구는
                # 회의 목록처럼 특정 질문에만 필요한 것들이라 auto 로 둔다.
                payload["tool_choice"] = "auto"

            try:
                response = await client.post(CHAT_URL, headers=GMS_HEADERS, json=payload)
                response.raise_for_status()
                result_json = response.json()

                choices = result_json.get("choices") or []
                if not choices:
                    raise ValueError("빈 choices 응답")
                message = choices[0].get("message", {})
                # LLM의 응답을 그대로 대화 기록에 추가 (tool_calls가 포함되어 있을 수 있음)
                messages.append(message)
            except Exception:
                # GMS(외부 LLM) 통신 실패는 서버 오류로 명확히 전달한다. (상세 내용은 로그로만)
                logger.exception("GMS API 호출 오류")
                raise HTTPException(status_code=502, detail="AI 응답 생성 중 오류가 발생했습니다.")

            if tools_enabled and message.get("tool_calls"):
                print(f"🛠️ [도구 호출 감지 - {attempt+1}차] {len(message['tool_calls'])}개의 함수 호출")
                for tool_call in message["tool_calls"]:
                    func_name = tool_call["function"]["name"]
                    func_result_str = await execute_tool(
                        func_name,
                        tool_call["function"]["arguments"],
                        member_id=member_id,
                        project_id=project_id,
                    )
                    # 도구 실행 결과를 LLM에게 반환하는 메시지 추가
                    messages.append({
                        "role": "tool",
                        "tool_call_id": tool_call["id"],
                        "name": func_name,
                        "content": func_result_str
                    })

                # 결과(tool 역할)를 추가했으므로 루프를 돌아 LLM에게 다시 전송
                continue

            # tool_calls가 없으면 최종 텍스트 응답임
            final_text = link_citations(message.get("content", ""), found, project_id)
            print("✅ [에이전트 챗봇 연산 완료]\n")
            return {"summary": final_text}

        print(f"⚠️ [에이전트 강제 종료] 최대 호출 횟수({MAX_TOOL_TURNS}회) 초과")
        raise HTTPException(
            status_code=504,
            detail="정보를 검색하는 데 너무 많은 시간이 소요되어 응답을 완료하지 못했습니다.",
        )


def link_citations(text: str, found: list[dict], project_id: int) -> str:
    """
    답변에 박힌 `[1]`, `[2][3]` 을 문서 마크다운 링크로 바꾼다.

    번호는 found 의 1-based 인덱스다. 모델이 준 것은 그 숫자뿐이고 URL 은 여기서 만든다 —
    모델에게 UUID 를 쓰게 하면 옮겨 적다가 틀린다.

      "구글만 지원합니다 [1]."
        → "구글만 지원합니다 [API 명세서](projects/7/documents/2222-...)."

    붙어 있는 인용(`[1][2]`)은 한 덩어리로 처리하고 **같은 문서면 링크를 하나만** 남긴다.
    같은 문서의 다른 절이 여러 조각으로 뽑히는 일이 흔해서, 안 그러면 똑같은 링크가
    나란히 두 번 찍힌다.

    found 에 없는 번호는 지운다. 모델이 만들어낸 것이라 가리킬 문서가 없고, 그대로 두면
    답변에 `[7]` 같은 찌꺼기가 남는다.
    """
    if not text or not found:
        # 검색을 안 했는데 번호가 있다면 전부 환각이다. 찌꺼기만 걷어낸다.
        return _CITATION_RUN.sub("", text).strip() if text else text

    def replace(match: re.Match) -> str:
        links = []
        seen = set()
        for raw in _CITATION_NUM.findall(match.group()):
            i = int(raw)
            if not (1 <= i <= len(found)):
                logger.warning("답변에 없는 출처 번호 [%d] 가 있어 제거함", i)
                continue
            chunk = found[i - 1]
            key = (chunk["source"], chunk["sourceId"])
            if key in seen:
                continue
            seen.add(key)
            if chunk["source"] == "minutes":
                url = MINUTES_URL.format(project_id=project_id, meeting_id=chunk["sourceId"])
            else:
                url = DOCUMENT_URL.format(project_id=project_id, document_id=chunk["sourceId"])
            links.append(f"[{chunk['title']}]({url})")
        return "".join(links)

    return _CITATION_RUN.sub(replace, text)
