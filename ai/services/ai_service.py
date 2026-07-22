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

    def generate_chat_stream(self, prompt: str, max_tokens: int = 4096):
        """회의 중 실시간 챗봇 질의응답용 (스트리밍) - gpt-4.1-nano 모델 사용"""
        print(f"\n▶️ [GMS 실시간 챗봇 연산 시작] 입력된 프롬프트: {prompt}")

        payload = {
            "model": "gpt-4.1-nano",
            "messages": [
                {"role": "system", "content": "Answer in Korean"},
                {"role": "user", "content": prompt},
            ],
            "max_tokens": max_tokens,
            "temperature": 0.3,
            "stream": True,
        }

        try:
            with requests.post(
                self.api_url, headers=self.headers, json=payload, stream=True, timeout=60
            ) as response:
                response.raise_for_status()
                for line in response.iter_lines(decode_unicode=True):
                    if line:
                        # Server-Sent Events (SSE) 파싱 ("data: {...}")
                        if line.startswith("data: "):
                            data_str = line[6:]
                            if data_str == "[DONE]":
                                break
                            try:
                                chunk = json.loads(data_str)
                                choices = chunk.get("choices", [])
                                if choices:
                                    delta = choices[0].get("delta", {})
                                    content = delta.get("content", "")
                                    if content:
                                        yield content
                            except json.JSONDecodeError:
                                pass
            print("\n✅ [GMS 스트리밍 연산 완료]\n")
        except Exception as e:
            print(f"❌ GMS 스트리밍 호출 중 오류 발생: {e}")
            yield f"\n[오류 발생: {e}]"

    def generate_summary(self, stt_transcript: str, previous_minutes: str = "") -> dict:
        """회의 종료 후 통합 요약용 - gpt-5 모델 사용"""
        print(f"\n▶️ [GMS 통합 요약 연산 시작]")
        
        prompt = f"다음은 회의 STT 스크립트입니다.\n{stt_transcript}\n\n"
        if previous_minutes:
            prompt += f"참조 문서(이전 회의록 등):\n{previous_minutes}\n\n"
        prompt += "위 내용을 종합하여 체계적인 회의록/기획서를 작성해 주세요."

        payload = {
            "model": "gpt-5",
            "messages": [
                {"role": "developer", "content": "Answer in Korean"},
                {"role": "user", "content": prompt},
            ],
            # 스트리밍 없이 한 번에 반환
        }

        try:
            response = requests.post(self.api_url, headers=self.headers, json=payload, timeout=120)
            response.raise_for_status()
            
            result_json = response.json()
            generated_text = result_json.get("choices", [])[0].get("message", {}).get("content", "")
            
            print("✅ [GMS 요약 연산 완료]\n")
            return {"generated_text": generated_text}
            
        except requests.exceptions.HTTPError as e:
            error_msg = f"❌ GMS API 호출 HTTP 오류: {e.response.text}"
            print(error_msg)
            return {"error": error_msg}
        except Exception as e:
            error_msg = f"❌ GMS API 호출 중 오류 발생: {e}"
            print(error_msg)
            return {"error": error_msg}


# 외부에서는 ai_service 인스턴스를 import해서 사용
ai_service = AIService()

