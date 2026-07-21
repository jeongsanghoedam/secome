import os
import torch
from pathlib import Path
from transformers import AutoModelForCausalLM, AutoTokenizer, BitsAndBytesConfig

base_dir = Path(__file__).parent
model_dir = base_dir / "model"
quan_dir = base_dir / "quan"

if not model_dir.exists():
    print(f"오류: 양자화할 모델 폴더 '{model_dir}'가 없습니다.")
    exit(1)

print(f"'{model_dir}'에서 모델을 불러와 4-bit 양자화를 진행합니다...")

# 4비트 양자화 설정
quantization_config = BitsAndBytesConfig(
    load_in_4bit=True,
    bnb_4bit_compute_dtype=torch.float16,
    bnb_4bit_quant_type="nf4",
    bnb_4bit_use_double_quant=True
)

# 토크나이저 로드
tokenizer = AutoTokenizer.from_pretrained(model_dir)

# 양자화 설정 적용하여 모델 로드
model = AutoModelForCausalLM.from_pretrained(
    model_dir,
    quantization_config=quantization_config,
    device_map="auto"
)

print(f"양자화 완료! '{quan_dir}'에 저장합니다...")

# 모델 및 토크나이저 저장
quan_dir.mkdir(parents=True, exist_ok=True)
model.save_pretrained(quan_dir)
tokenizer.save_pretrained(quan_dir)

print("저장 완료!")
