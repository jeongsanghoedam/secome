import requests
import json
from core.config import GMS_KEY, GMS_API_URL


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
        print("✅ GMS API(외부 LLM) 통신 준비 완료!")


    # ---------------------------------------------------------
    # 회의 비서 4종 로직 (사전 회의록, 식순 요약, 최종 요약, 요약 교정)
    # ---------------------------------------------------------

    def generate_pre_meeting_notes(self, data: 'PreMeetingGenerateRequest') -> dict:
        print(f"📝 [사전 회의록 생성 시작] 회의 제목: {data.meetingTitle}")
        
        # 프롬프트 조립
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

        # LLM 호출
        result = self.generate_rag_chat_completion(user_prompt="사전 회의록 작성해 줘.", context=prompt, output_format="markdown")
        
        if "error" in result:
            return result
            
        return {"preMeetingMinutes": result.get("summary")}

    def generate_section_summary(self, data: 'SectionSummaryRequest') -> dict:
        print(f"✂️ [식순 요약 생성 시작] 식순 제목: {data.sectionTitle}")
        
        prompt = f"다음은 '{data.sectionTitle}' 식순에서 진행된 대화 내용(STT)이야. 핵심 내용과 결정 사항을 1~2문장으로 간결하게 요약해 줘.\n\n"
        for t in data.transcripts:
            prompt += f"[{t.spokenAt}] {t.speaker}: {t.content}\n"
            
        result = self.generate_rag_chat_completion(user_prompt="대화 내용을 요약해 줘.", context=prompt, output_format="text")
        
        if "error" in result:
            return result
            
        return {"summary": result.get("summary")}

    def revise_section_summary(self, data: 'SectionRevisionRequest') -> dict:
        print(f"🔄 [식순 요약 교정 시작] 식순 제목: {data.sectionTitle}")
        
        prompt = f"다음은 회의의 최종 결정사항이 담긴 '최종 회의록'과, 과거에 작성되었던 '{data.sectionTitle}' 식순의 '기존 요약본'입니다.\n"
        prompt += "최종 회의록의 내용과 모순되지 않도록 기존 요약본을 교정(업데이트)해 줘. 교정된 내용만 간결하게 반환할 것.\n\n"
        prompt += f"[기존 요약본]\n{data.originalSectionSummary}\n\n"
        prompt += f"[최종 회의록]\n{data.finalMeetingSummary}\n"
            
        result = self.generate_rag_chat_completion(user_prompt="최종 회의록을 바탕으로 기존 요약본을 교정해 줘.", context=prompt, output_format="text")
        
        if "error" in result:
            return result
            
        return {"revisedSummary": result.get("summary")}

    def generate_final_meeting_summary(self, data: 'FinalMeetingSummaryRequest') -> dict:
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

        result = self.generate_rag_chat_completion(user_prompt="모든 정보를 종합해서 최종 회의록을 작성해 줘.", context=prompt, output_format="markdown")
        
        if "error" in result:
            return result
            
        return {"finalSummary": result.get("summary")}


    def retrieve_context_from_api(self, user_prompt: str) -> str:
        """백엔드(Spring Boot)의 검색 API를 호출하여 연관 문서(Context)를 받아옴"""
        # 백엔드의 실제 검색 API 엔드포인트 주소 (가정)
        # TODO: 백엔드에 해당 API가 구현되면 주소를 맞추어야 함
        backend_search_url = "http://localhost:8080/api/v1/documents/search"
        
        print(f"🔍 [백엔드 RAG 검색 API 호출 시도] 질문: {user_prompt}")
        try:
            # 백엔드 API에 검색 요청
            response = requests.get(backend_search_url, params={"query": user_prompt}, timeout=3)
            response.raise_for_status()
            
            data = response.json()
            docs = data.get("documents", [])
            context_text = "\n\n".join([doc.get("content", "") for doc in docs])
            
            if context_text:
                print("✅ [검색 완료] 백엔드에서 관련 문서를 성공적으로 가져왔습니다.")
                return context_text
            else:
                print("⚠️ [검색 결과 없음] 백엔드에서 관련 문서를 찾지 못했습니다.")
                return ""
                
        except requests.exceptions.RequestException as e:
            # 백엔드 API가 아직 구현되지 않았거나 서버 통신 실패 시 Fallback(가짜 데이터 반환)
            print(f"❌ [백엔드 검색 API 호출 실패] (아직 미구현됨): {e}")
            print("⚠️ 임시 Mock(가짜) 컨텍스트 데이터를 반환합니다.")
            mock_context = (
                "## 임시 프로젝트 기획서 (Mock Data)\n"
                "- 회원가입 로직: 사용자는 프론트엔드에서 구현된 소셜 로그인(구글)을 통해서만 가입할 수 있습니다.\n"
                "- 데이터베이스: 기존 MySQL에서 PostgreSQL로 마이그레이션이 완료되었습니다."
            )
            return mock_context

    def generate_rag_chat_completion(self, user_prompt: str, context: str, output_format: str) -> dict:
        """RAG 기반 챗봇 질의응답 (단일 JSON 반환)"""
        print(f"\n▶️ [GMS RAG 챗봇 연산 시작] 입력 프롬프트: {user_prompt}")
        
        # Context가 비어있다면 백엔드에서 검색해오기 (또는 Mock 데이터 반환)
        if not context or context.strip() == "":
            context = self.retrieve_context_from_api(user_prompt)
        
        system_content = f"Answer in Korean. Please provide the output in {output_format} format."
        if context:
            system_content += f"\n\n[참조할 문서 컨텍스트]\n{context}"
            
        payload = {
            "model": "gpt-4.1-nano",
            "messages": [
                {"role": "system", "content": system_content},
                {"role": "user", "content": user_prompt},
            ],
            "max_tokens": 4096,
            "temperature": 0.3,
            "stream": False,
        }

        try:
            response = requests.post(self.api_url, headers=self.headers, json=payload, timeout=60)
            response.raise_for_status()
            
            result_json = response.json()
            generated_text = result_json.get("choices", [])[0].get("message", {}).get("content", "")
            
            print("✅ [GMS RAG 챗봇 연산 완료]\n")
            return {"summary": generated_text}
            
        except Exception as e:
            error_msg = f"❌ GMS 호출 오류: {e}"
            print(error_msg)
            return {"summary": error_msg}


# 외부에서는 ai_service 인스턴스를 import해서 사용
ai_service = AIService()

