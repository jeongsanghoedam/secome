import torch
from transformers import AutoModelForCausalLM, AutoTokenizer
from core.config import MODEL_DIR

class AIService:
    _instance = None
    
    def __new__(cls):
        # 싱글톤 패턴으로 모델이 메모리에 한 번만 올라가도록 관리
        if cls._instance is None:
            cls._instance = super(AIService, cls).__new__(cls)
            cls._instance._initialize()
        return cls._instance

    def _initialize(self):
        print(f"'{MODEL_DIR}'에서 모델을 불러오는 중입니다... 잠시만 기다려주세요!")
        try:
            self.tokenizer = AutoTokenizer.from_pretrained(MODEL_DIR)
            self.model = AutoModelForCausalLM.from_pretrained(
                MODEL_DIR,
                device_map="auto",
                torch_dtype=torch.float16
            )
            print("✅ 모델 로드 완료!")
        except Exception as e:
            print(f"❌ 모델 로드 실패: {e}")
            self.tokenizer = None
            self.model = None

    def generate(self, prompt: str, max_tokens: int = 150) -> dict:
        if self.model is None or self.tokenizer is None:
            return {"error": "모델이 제대로 로드되지 않았습니다. 서버 로그를 확인하세요."}
        
        # 터미널에 연산 진입을 알리는 로그 출력
        print(f"\\n▶️ [모델 연산 시작] 입력된 프롬프트: {prompt}")
        print(f"⏳ 모델이 답변을 생성하고 있습니다. (CPU 환경일 경우 시간이 다소 소요됩니다...)")
        
        inputs = self.tokenizer(prompt, return_tensors="pt").to(self.model.device)
        
        with torch.no_grad():
            outputs = self.model.generate(
                **inputs,
                max_new_tokens=max_tokens,
                pad_token_id=self.tokenizer.eos_token_id
            )
        
        generated_text = self.tokenizer.decode(outputs[0], skip_special_tokens=True)
        
        # 터미널에 완료를 알리는 로그 출력
        print(f"✅ [모델 연산 완료] 생성된 텍스트 반환됨!\\n")
        
        return {"generated_text": generated_text}

# 외부에서는 ai_service 인스턴스를 import해서 사용
ai_service = AIService()
