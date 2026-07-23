import httpx
import json
import logging
from fastapi import HTTPException
from core.config import GMS_KEY, GMS_API_URL
from services import db_queries
from services.db_queries import AuthorizationError

logger = logging.getLogger("ai_service")

# get_member_info(이메일 등 개인정보 조회) 도구는 개인정보 보호를 위해 제거함.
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
    "get_project_details": db_queries.get_project_details,
    "get_meeting_info": db_queries.get_meeting_info,
    "search_documents": db_queries.search_documents,
    "get_document_content": db_queries.get_document_content,
}

class AIService:
    _instance = None

    def __new__(cls):
        # 싱글톤 패턴 유지
        if cls._instance is None:
            cls._instance = super(AIService, cls).__new__(cls)
            cls._instance._initialize()
        return cls._instance

    def _initialize(self):
        self.api_url = GMS_API_URL
        self.headers = {
            "Content-Type": "application/json",
            "Authorization": f"Bearer {GMS_KEY}",
        }
        print("✅ GMS API(외부 LLM) 비동기 통신 준비 완료!")

    # ---------------------------------------------------------
    # 회의 비서 4종 로직 (사전 회의록, 식순 요약, 최종 요약, 요약 교정)
    # ---------------------------------------------------------

    async def generate_pre_meeting_notes(self, data: 'PreMeetingGenerateRequest') -> dict:
        print(f"📝 [사전 회의록 생성 시작] 회의 제목: {data.meetingTitle}")
        
        prompt = f"다음 정보를 바탕으로 참석자들이 읽기 좋은 '사전 회의록(가이드)'을 마크다운 형식으로 작성해 줘.\n\n"
        prompt += f"- 회의 제목: {data.meetingTitle}\n"
        if data.purpose:
            prompt += f"- 회의 목적: {data.purpose}\n"
        if data.decisionGoal:
            prompt += f"- 의결 목표: {data.decisionGoal}\n"
            
        if data.sections:
            prompt += "- 식순:\n"
            for s in data.sections:
                prompt += f"  * {s.title} ({s.expectedDurationMin}분 예상)\n"
                
        if data.referenceDocuments:
            prompt += "\n- 참고 문서 내용:\n"
            for doc in data.referenceDocuments:
                prompt += f"  {doc}\n"

        result = await self.generate_agentic_chat_completion(user_prompt="사전 회의록 작성해 줘.", context=prompt, output_format="markdown")
        return {"preMeetingMinutes": result.get("summary")}

    async def generate_section_summary(self, data: 'SectionSummaryRequest') -> dict:
        print(f"✂️ [식순 요약 생성 시작] 식순 제목: {data.sectionTitle}")
        
        prompt = f"다음은 '{data.sectionTitle}' 식순에서 진행된 대화 내용(STT)이야. 핵심 내용과 결정 사항을 1~2문장으로 간결하게 요약해 줘.\n\n"
        for t in data.transcripts:
            prompt += f"[{t.spokenAt}] {t.speaker}: {t.content}\n"
            
        result = await self.generate_agentic_chat_completion(user_prompt="대화 내용을 요약해 줘.", context=prompt, output_format="text")
        return {"summary": result.get("summary")}

    async def revise_section_summary(self, data: 'SectionRevisionRequest') -> dict:
        print(f"🔄 [식순 요약 교정 시작] 식순 제목: {data.sectionTitle}")
        
        prompt = f"다음은 회의의 최종 결정사항이 담긴 '최종 회의록'과, 과거에 작성되었던 '{data.sectionTitle}' 식순의 '기존 요약본'입니다.\n"
        prompt += "최종 회의록의 내용과 모순되지 않도록 기존 요약본을 교정(업데이트)해 줘. 교정된 내용만 간결하게 반환할 것.\n\n"
        prompt += f"[기존 요약본]\n{data.originalSectionSummary}\n\n"
        prompt += f"[최종 회의록]\n{data.finalMeetingSummary}\n"
            
        result = await self.generate_agentic_chat_completion(user_prompt="최종 회의록을 바탕으로 기존 요약본을 교정해 줘.", context=prompt, output_format="text")
        return {"revisedSummary": result.get("summary")}

    async def generate_final_meeting_summary(self, data: 'FinalMeetingSummaryRequest') -> dict:
        print(f"📊 [최종 회의록 생성 시작] 회의 제목: {data.meetingTitle}")
        
        prompt = f"다음은 방금 종료된 '{data.meetingTitle}' 회의의 정보와 전체 대화 기록이야. 이를 종합하여 완벽한 '최종 회의록(기획서)'을 마크다운으로 작성해 줘.\n\n"
        
        if data.purpose:
            prompt += f"- 회의 목적: {data.purpose}\n"
        if data.decisionGoal:
            prompt += f"- 의결 목표: {data.decisionGoal}\n"
            
        if data.sectionSummaries:
            prompt += "\n- 식순별 중간 요약:\n"
            for s in data.sectionSummaries:
                prompt += f"  * {s.title}: {s.summary}\n"
                
        if data.transcripts:
            prompt += "\n- 전체 대화 기록(STT):\n"
            for t in data.transcripts:
                prompt += f"  [{t.speaker}]: {t.content}\n"
                
        if data.referenceDocuments:
            prompt += "\n- 참고 문서:\n"
            for doc in data.referenceDocuments:
                prompt += f"  {doc}\n"

        result = await self.generate_agentic_chat_completion(user_prompt="모든 정보를 종합해서 최종 회의록을 작성해 줘.", context=prompt, output_format="markdown")
        return {"finalSummary": result.get("summary")}

    # ---------------------------------------------------------
    # 에이전트 루프 로직 (Function Calling 연동)
    # ---------------------------------------------------------
    
    async def generate_agentic_chat_completion(
        self,
        user_prompt: str,
        context: str = "",
        output_format: str = "text",
        member_id: int = None,
        project_id: int = None,
    ) -> dict:
        """
        도구 사용(Function Calling)을 포함한 비동기 Agentic RAG 질의응답.

        member_id와 project_id가 모두 주어졌을 때만 DB 조회 도구가 활성화된다.
        (인증되지 않은 요청/회의 요약 등 순수 생성 작업에서는 DB 도구를 노출하지 않는다.)
        모든 DB 도구는 요청자(member_id)의 프로젝트 멤버십을 강제 검증한다.
        """
        print(f"\n▶️ [에이전트 챗봇 연산 시작] 입력 프롬프트: {user_prompt}")

        # 인증된 요청 컨텍스트가 있을 때만 도구(DB 접근)를 활성화한다.
        tools_enabled = member_id is not None and project_id is not None

        system_content = f"You are a helpful AI assistant for the 'Secome' project management tool. Answer in Korean. Please provide the output in {output_format} format."
        if tools_enabled:
            system_content += (
                f"\n\n[요청자 컨텍스트] 현재 요청자의 member_id={member_id}, "
                f"현재 프로젝트 project_id={project_id} 입니다. "
                "프로젝트/문서 관련 도구를 호출할 때는 반드시 이 project_id를 사용하세요. "
                "요청자가 접근 권한이 없는 데이터는 조회할 수 없습니다."
            )
        if context:
            system_content += f"\n\n[백엔드에서 넘겨준 참조 문서(Context)]\n{context}"

        messages = [
            {"role": "system", "content": system_content},
            {"role": "user", "content": user_prompt},
        ]

        async with httpx.AsyncClient(timeout=60.0) as client:
            # 최대 5번의 핑퐁(While loop)으로 도구 호출 제어
            for attempt in range(5):
                payload = {
                    "model": "gpt-4.1-nano",
                    "messages": messages,
                    "max_tokens": 4096,
                    "temperature": 0.3,
                }
                if tools_enabled:
                    payload["tools"] = TOOLS_SCHEMA
                    payload["tool_choice"] = "auto"

                try:
                    response = await client.post(self.api_url, headers=self.headers, json=payload)
                    response.raise_for_status()
                    result_json = response.json()

                    message = result_json.get("choices", [])[0].get("message", {})
                    # LLM의 응답을 그대로 대화 기록에 추가 (tool_calls가 포함되어 있을 수 있음)
                    messages.append(message)
                except Exception as e:
                    # GMS(외부 LLM) 통신 실패는 서버 오류로 명확히 전달한다. (상세 내용은 로그로만)
                    logger.exception("GMS API 호출 오류")
                    raise HTTPException(status_code=502, detail="AI 응답 생성 중 오류가 발생했습니다.")

                if tools_enabled and message.get("tool_calls"):
                    print(f"🛠️ [도구 호출 감지 - {attempt+1}차] {len(message['tool_calls'])}개의 함수 호출")
                    for tool_call in message["tool_calls"]:
                        func_name = tool_call["function"]["name"]
                        func_result_str = await self._execute_tool(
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
                final_text = message.get("content", "")
                print("✅ [에이전트 챗봇 연산 완료]\n")
                return {"summary": final_text}

            print("⚠️ [에이전트 강제 종료] 최대 호출 횟수(5회) 초과")
            raise HTTPException(
                status_code=504,
                detail="정보를 검색하는 데 너무 많은 시간이 소요되어 응답을 완료하지 못했습니다.",
            )

    async def _execute_tool(self, func_name: str, raw_arguments: str, member_id: int, project_id: int) -> str:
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

ai_service = AIService()
