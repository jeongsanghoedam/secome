"""
실시간 챗봇 (gpt-4.1-nano + Function Calling).

도구 호출 루프를 여기서 돈다. 도구 정의·실행은 chat/tools.py 가 담당한다.

출처(sources)는 이 계층이 소유한다. 의미 검색 도구가 찾은 조각의 documentId 를 여기에
모아 응답에 실어 내린다 — LLM 에게는 [번호]만 보여준다. 모델에게 UUID 를 뱉게 하면
한 글자씩 틀리기 때문이다. (rag/retrieval.py 의 format_context 주석 참고)
"""
import logging

import httpx
from fastapi import HTTPException

from chat.prompts import system as system_prompt
from chat.tools import TOOLS_SCHEMA, execute_tool
from core.config import CHAT_MODEL, CHAT_MAX_TOKENS, CHAT_TEMPERATURE
from llm.client import CHAT_TIMEOUT_SECONDS, CHAT_URL, GMS_HEADERS

logger = logging.getLogger("chat.service")

# 도구 호출 핑퐁 상한. 넘기면 504 로 끊는다.
MAX_TOOL_TURNS = 5


async def run_agentic_chat(
    user_prompt: str,
    context: str = "",
    output_format: str = "text",
    member_id: int = None,
    project_id: int = None,
) -> dict:
    """
    도구 사용(Function Calling)을 포함한 비동기 Agentic RAG 질의응답. (gpt-4.1-nano)

    member_id와 project_id가 모두 주어졌을 때만 DB 조회 도구가 활성화된다.
    (인증되지 않은 요청/회의 요약 등 순수 생성 작업에서는 DB 도구를 노출하지 않는다.)
    모든 DB 도구는 요청자(member_id)의 프로젝트 멤버십을 강제 검증한다.
    """
    print(f"\n▶️ [에이전트 챗봇(nano) 연산 시작] 입력 프롬프트: {user_prompt}")

    # 인증된 요청 컨텍스트가 있을 때만 도구(DB 접근)를 활성화한다.
    tools_enabled = member_id is not None and project_id is not None

    system_content = system_prompt.build(
        output_format=output_format,
        context=context,
        member_id=member_id,
        project_id=project_id,
        tools_enabled=tools_enabled,
    )

    messages = [
        {"role": "system", "content": system_content},
        {"role": "user", "content": user_prompt},
    ]

    # 의미 검색이 찾은 출처. 도구가 여러 번 호출되면 번호를 이어가며 여기에 쌓인다.
    # LLM 에게는 [번호]만 보이고, documentId 는 이 목록에만 있다.
    sources: list[dict] = []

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
                        sources=sources,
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
            final_text = message.get("content", "")
            print(f"✅ [에이전트 챗봇 연산 완료] 출처 {len(sources)}건\n")
            return {"summary": final_text, "sources": sources}

        print(f"⚠️ [에이전트 강제 종료] 최대 호출 횟수({MAX_TOOL_TURNS}회) 초과")
        raise HTTPException(
            status_code=504,
            detail="정보를 검색하는 데 너무 많은 시간이 소요되어 응답을 완료하지 못했습니다.",
        )
