# AI 백엔드 프로젝트 (AIGENTS) 개발 가이드라인

본 문서는 `ai/readme.md` 및 `ai/plan.md`의 구조를 기반으로 작성된 AI 에이전트 및 개발자를 위한 프로젝트 규칙(Rules)과 구조 명세서입니다. AI 관련 코드를 작성하거나 수정할 때 반드시 아래의 규칙을 준수해야 합니다.

## 1. 아키텍처 및 서버 라우팅 (Architecture & Server Routing)
*   **EC2 FastAPI 메인 백엔드 서버:** 클라이언트 요청 및 비즈니스 로직(DB) 처리 담당.
    *   **Light Task (실시간 챗봇, RAG 검색):** 내부망을 통해 자체 GPU 서버로 요청 위임.
    *   **Heavy Task (전체 회의 최종 요약, 핵심 문서 갱신):** 외부 `GPT-5.5 (OpenAI API)` 직접 호출 (GPU 서버 부하 방지 및 최고 품질 결과물 도출).
*   **GPU 서버 (FastAPI 추론 서버):** 자체 파인튜닝 및 양자화된 7B 모델과 임베딩 모델을 로드하여 추론(Inference) 전담. `Ollama` 서빙 엔진과 연동하여 모델을 배포하고 응답 속도 및 안정성을 극대화.

## 2. 기술 스택 및 환경 설정 (Tech Stack & Environment)
*   **프로그래밍 언어:** Python 3.10 이상
*   **백엔드 프레임워크:** FastAPI (비동기 API 처리)
*   **서버 포트 번호:** 
*   **딥러닝 코어:** PyTorch
*   **학습 및 모델 로드:** Hugging Face `transformers`, `PEFT`, `bitsandbytes` (양자화 및 QLoRA 학습용), `Unsloth`, `Axolotl`
*   **LLM 서빙 엔진:** `vLLM` (최적화 엔진), `Ollama`, `TGI` 중 선택
*   **RAG 프레임워크:** `LangChain` 또는 `LlamaIndex`
*   **Vector DB:** ChromaDB, Milvus, Qdrant 중 선택

## 3. 사용 모델 규격 및 역할 (Models)
*   **Heavy Task 모델:** `GPT-5.5 (OpenAI API)`
    *   **역할:** 회의 후 아카이브 최종 요약, 핵심 문서 갱신 (전체 회의 문맥 이해 및 종합 평가).
*   **Light Task 실시간 챗봇 모델:** `Qwen2.5-7B` (자체 GPU 서빙, 반드시 양자화 적용)
    *   **역할:** 회의 중 실시간 섹션 요약 및 간단한 대화형 질의응답 (빠른 Latency 필요).
*   **문서 임베딩 모델 (RAG용):** `BAAI/bge-m3` 등
    *   **역할:** 사내 문서 및 과거 회의록 검색을 위한 텍스트 벡터화 (하이브리드 검색 지원).

## 4. 파인튜닝 전략 및 모델 운영 (Fine-tuning & Operations)
*   **초기 운영:** 프롬프트 엔지니어링으로 7B 모델 서빙, 사용자 피드백(AI 요약 수정 내역 등) 데이터 수집.
*   **학습 및 양자화 필수:** 수집된 데이터로 `Unsloth`, `Axolotl`을 활용해 QLoRA 파이프라인 가동. 추론 속도 및 VRAM 절약을 위해 반드시 양자화(Quantization)를 거칩니다.
    *   **목적별 학습(LLM):** SFT(지도 학습), CPT(도메인 적응 학습), DPO(선호도 최적화) 및 이들을 결합한 최신 기법인 **ORPO** 적극 활용.
    *   **임베딩 모델 학습(RAG):** Sentence-Transformers Fine-tuning을 통해 Triplet 데이터를 구축, 검색 정확도 극대화.
*   **모델 변환 및 배포 (Deployment):** 양자화가 완료된 최종 모델은 사용자가 지정한 `Ollama` 환경에서 서빙될 수 있도록 **GGUF 포맷으로 변환(Export)**한 뒤, 추론 서버에 배포(Serve)합니다.
*   **명시적 버전 관리:** 파인튜닝 및 변환된 배포 모델은 반드시 명확한 버전을 부여하여 관리합니다 (예: `v1.0-4bit-ORPO.gguf`).
*   **가성비/효율성 최우선:** 여러 성능 평가를 거쳐 가장 자원 대비 효율이 좋은 AI 모델을 선별하여 투입합니다.

## 5. 통신 API 명세 (API Specifications)
FastAPI 서버에서 아래의 요청(Request) 규격에 맞게 DTO 구조를 설계하고 엔드포인트를 구현해야 합니다.

### 5.1. 실시간 챗봇 질의 요청 (Real-time Chatbot - Light Task)
*   **사용 모델:** Qwen2.5-7B (자체 GPU 서버로 라우팅)
*   **요청 포맷 (JSON):**
    ```json
    {
      "userPrompt": "string (유저 프롬프트)",
      "context": "string (참고할 문서의 제목 등 문맥 정보)",
      "outputFormat": "markdown (출력 포맷)",
      "currentUrl": "string (요청이 발생한 URL)"
    }
    ```

### 5.2. 회의 종료 후 통합 요약 요청 (Post-Meeting Summary - Heavy Task)
*   **사용 모델:** GPT-5.5 (외부 API 직접 호출)
*   **요청 포맷 (JSON):**
    ```json
    {
      "sttTranscript": "string (전체 회의 STT 스크립트 내용)",
      "previousMinutes": "string (사전 주간 회의 안건 등 관련 문서)",
      "outputFormat": "markdown (출력 포맷)"
    }
    ```
