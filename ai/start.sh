#!/bin/bash
set -e

echo "Starting Ollama in the background..."
ollama serve &
OLLAMA_PID=$!

echo "Waiting for Ollama server to be ready..."
while ! curl -s http://localhost:11434/api/tags >/dev/null; do
    sleep 1
done
echo "Ollama server is up and running!"

echo "Downloading Qwen2.5 GGUF model from HuggingFace..."
# HUGGINGFACE_TOKEN 환경변수가 주입되어야 작동합니다.
python download_model.py

echo "Creating Ollama model 'secomiai' with Modelfile..."
ollama create secomiai -f Modelfile

echo "Starting FastAPI Server..."
# Ollama와 통신을 위해 컨테이너 내부 7777 포트로 실행
uvicorn main:app --host 0.0.0.0 --port 7777
