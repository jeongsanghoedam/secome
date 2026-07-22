import requests
import json

class AIService:
    _instance = None
    
    def __new__(cls):
        # 싱글톤 패턴 유지
        if cls._instance is None:
            cls._instance = super(AIService, cls).__new__(cls)
            cls._instance._initialize()
        return cls._instance

    def _initialize(self):
        # Ollama 환경에서는 파이썬 메모리에 모델을 로드하지 않습니다!
        # 대신 Ollama 서버가 켜져 있는지 주소를 세팅합니다.
        self.ollama_url = "http://127.0.0.1:11434/api/chat"
        # 나중에 GGUF 모델을 Ollama에 등록하실 때 사용할 이름입니다.
        self.model_name = "secomiai"
        print("✅ Ollama API 통신 준비 완료!")

    def generate(self, prompt: str, max_tokens: int = 150) -> dict:
        print(f"\n▶️ [Ollama 연산 시작] 입력된 프롬프트: {prompt}")
        
        # 앞서 알려드린 시스템 프롬프트(ChatML 방식)를 적용한 대화 목록 구성
        messages = [
            {"role": "system", "content": "너는 친절하고 명확하게 대답해주는 AI 챗봇이야. 유저의 질문에 대화 형식으로 자연스럽게 답변해줘."},
            {"role": "user", "content": prompt}
        ]
        
        payload = {
            "model": self.model_name,
            "messages": messages,
            "stream": False,
            "options": {
                "num_predict": max_tokens
            }
        }
        
        try:
            response = requests.post(self.ollama_url, json=payload, timeout=60)
            response.raise_for_status()
            
            result_json = response.json()
            generated_text = result_json.get("message", {}).get("content", "")
            
            print(f"✅ [Ollama 연산 완료] 생성된 텍스트 반환됨!\n")
            return {"generated_text": generated_text}
            
        except requests.exceptions.ConnectionError:
            error_msg = "❌ Ollama 서버와 연결할 수 없습니다. Ollama 프로그램이 켜져 있는지 확인해주세요."
            print(error_msg)
            return {"error": error_msg}
        except Exception as e:
            error_msg = f"❌ Ollama 호출 중 오류 발생: {e}"
            print(error_msg)
            return {"error": error_msg}

    def generate_stream(self, prompt: str, max_tokens: int = 150):
        print(f"\n▶️ [Ollama 스트리밍 연산 시작] 입력된 프롬프트: {prompt}")
        
        messages = [
            {"role": "system", "content": "너는 친절하고 명확하게 대답해주는 AI 챗봇이야. 유저의 질문에 대화 형식으로 자연스럽게 답변해줘."},
            {"role": "user", "content": prompt}
        ]
        
        payload = {
            "model": self.model_name,
            "messages": messages,
            "stream": True,
            "options": {
                "num_predict": max_tokens
            }
        }
        
        try:
            with requests.post(self.ollama_url, json=payload, stream=True, timeout=60) as response:
                response.raise_for_status()
                # chunk_size=1로 설정하여 버퍼링 없이 즉각적으로 한 줄씩 읽어오게 합니다.
                for line in response.iter_lines(chunk_size=1):
                    if line:
                        chunk = json.loads(line)
                        content = chunk.get("message", {}).get("content", "")
                        if content:
                            yield content
            print(f"\n✅ [Ollama 스트리밍 연산 완료]\n")
        except Exception as e:
            print(f"❌ Ollama 스트리밍 호출 중 오류 발생: {e}")
            yield f"\n[오류 발생: {e}]"

# 외부에서는 ai_service 인스턴스를 import해서 사용
ai_service = AIService()
