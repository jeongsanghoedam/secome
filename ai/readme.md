# 프로젝트 세부 계획

## 1. 서버 환경 설정
*   **포트 번호:** 

## 2. 사용 모델 구성
*   **실시간 챗봇 모델:** `Qwen2.5-7B` (양자화 모델 적용)
*   **문서 임베딩 모델 (RAG용):** `BAAI/bge-m3`

### 2.1. 모델 배포 및 운영 원칙
> **"GPU 서버에서 학습(러닝) 후 양자화를 진행하며, 버전을 명시하여 자원 대비 가장 효율이 좋은 AI를 선별해 사용한다."**
*   **학습 및 양자화:** GPU 서버에서 자체 파인튜닝 진행 후, 추론 속도 향상과 VRAM 절약을 위해 양자화(Quantization)를 거침
*   **버전 관리:** 생성된 각 모델은 반드시 명시적인 버전을 부여하여 추적 및 관리 (예: `v1.0-4bit`)
*   **최적화:** 성능 평가를 거쳐 가장 가성비/효율이 좋은 최종 모델을 서비스에 투입

## 3. 통신 API 명세

### 3.1. 실시간 챗봇 질의 요청 (Real-time Chatbot)
회의 중 가벼운 질의응답이나 즉각적인 피드백을 위한 요청 포맷입니다. (Qwen2.5-7B 처리)
```json
{
  "userPrompt": "이거 어떻게 수정해?",                        // 유저 프롬프트
  "context": "",                                           // 문서기반 요청일 경우 참고해야하는 문서의 제목
  "outputFormat": "markdown",                              // 출력포멧
  "currentUrl": "/dashboard/project-123/settings"          // 요청온 url
}
```

### 3.2. 회의 종료 후 통합 요약 요청 (Post-Meeting Summary)
회의가 종료된 후 생성된 전체 STT 스크립트와 참조 문서들을 한 번에 보내 종합적인 회의록/기획서를 GPT-5.5 모델에게 요청하기 위한 포맷입니다.
```json
{
  "sttTranscript": "김개발: 지난 회의에서 말씀드린 대로 FastAPI 서버 세팅은 완료되었습니다.\n이프론트: 네, 확인했습니다. 그럼 오늘 회의에서는 프론트엔드와 백엔드 API 연동 부분을 중점적으로 논의하시죠.\n김개발: 좋습니다. 챗봇 API는 POST /api/v1/chat/ask 로 맞춰두었으니 DTO 구조 맞춰서 작업해 주시면 됩니다.",
  "previousMinutes": "## 사전 주간 회의 안건\n1. 백엔드(FastAPI) 로컬 환경 구성 공유\n2. 프론트엔드-백엔드 간 API 통신 규격(DTO) 확정",
  "outputFormat": "markdown"
}
```

## 4. 예상 기술 스택 (Tech Stack)

### 4.1. 프로그래밍 언어 및 프레임워크
*   **언어:** Python 3.10+ (AI 생태계 표준)
*   **AI 백엔드 서버:** FastAPI (빠른 비동기 API 처리)

### 4.2. AI 모델 서빙 및 학습
*   **딥러닝 코어:** PyTorch
*   **모델 로드 및 학습:** Hugging Face `transformers`, `PEFT`, `bitsandbytes` (양자화 및 QLoRA 학습용)
*   **LLM 서빙 엔진:** `vLLM`, `Ollama` 또는 `TGI` (Qwen2.5-7B의 빠르고 효율적인 추론용)

### 4.3. RAG (검색 증강 생성) 파이프라인
*   **RAG 프레임워크:** LangChain 또는 LlamaIndex
*   **Vector DB:** ChromaDB, Milvus, Qdrant 중 택 1 (BAAI/bge-m3로 임베딩된 사내 문서 벡터 저장 및 검색)

## 5. 모델 가중치 다운로드 및 허깅페이스 업로드 가이드

AI 모델을 로컬 환경에 다운로드하거나, 학습(Fine-tuning)된 모델을 허깅페이스에 업로드하기 위한 파이썬 스크립트가 준비되어 있습니다. 
명령어에 인자를 복잡하게 입력할 필요 없이, `.env` 파일 설정만으로 간단하게 사용할 수 있습니다.

### 5.1. 초기 설정 (필수)
1. **관련 패키지 설치**
   `ai` 폴더 위치에서 아래 명령어를 실행하여 필수 패키지를 설치합니다.
   ```bash
   pip install -r requirements.txt
   ```
2. **환경 변수 세팅 (.env)**
   프로젝트 루트(`S15P11E105`)에 있는 `.env` 파일 하단에 발급받은 허깅페이스 토큰을 기입합니다.
   ```env
   # S15P11E105/.env
   HUGGINGFACE_TOKEN=본인의_허깅페이스_토큰
   ```

### 5.2. 기본 AI 모델 (ai 폴더 메인)
`ai` 폴더 메인에 위치한 스크립트는 서비스에 쓰일 메인 모델(`tnscjf3146/secomiAi`)을 관리합니다.
* **모델 다운로드:** 
  ```bash
  python download_model.py
  ```
  명령어 실행 시, 상위 폴더의 `.env`를 자동으로 참조하여 `ai/secomiai` 폴더에 모델이 다운로드됩니다.
* **모델 업로드(Push):**
  ```bash
  python push_model.py
  ```
  작업 완료 후 `ai/secomiai` 폴더 전체를 허깅페이스 리포지토리로 바로 업로드합니다.

### 5.3. 모델 학습 (ai/learning 폴더)
학습(Train/Fine-tuning)용 스크립트는 `learning` 폴더 내에 별도로 준비되어 있습니다.
1. `learning/.env.example`을 참고하여 `learning/.env`를 만들고, `MODEL_REPO_ID` 등의 값을 목적에 맞게 수정합니다.
2. **베이스 모델 다운로드:** `ai/learning` 디렉토리에서 `python download_model.py`를 실행하면 `learning/model` 폴더에 학습을 시작할 모델이 받아집니다.
3. **학습 결과 모델 업로드:** 학습이 끝나고 가중치가 업데이트된 뒤, `python push_model.py`를 실행하면 `learning/model` 폴더의 결과물이 허깅페이스 리포지토리로 즉시 푸시됩니다.

---

## 6. 전체 폴더 및 파일 구조

FastAPI의 Layered Architecture 패턴에 맞춘 `ai/` 디렉토리의 전체 구조입니다.

```text
ai/
  ├ .env                        # (Git 제외) 환경변수 (HuggingFace 토큰 등)
  ├ .dockerignore               # 도커 빌드 시 제외할 파일 목록
  ├ .gitignore                  # Git 커밋 시 제외할 파일 목록
  ├ Dockerfile                  # Ollama + FastAPI 통합 도커 컨테이너 빌드 파일
  ├ Modelfile                   # Ollama 전용 모델 세팅 (ChatML 템플릿, 시스템 프롬프트)
  ├ download_model.py           # HuggingFace에서 서빙용 메인 GGUF 가중치 다운로드 스크립트
  ├ main.py                     # FastAPI 애플리케이션 진입점 (Entry Point)
  ├ readme.md                   # AI 프로젝트 문서
  ├ requirements.txt            # 파이썬 패키지 의존성 목록
  ├ start.sh                    # 도커 컨테이너 실행 시 구동을 조율하는 자동화 스크립트
  │
  ├ api/                        # API 라우터 (엔드포인트) 모음
  │   ├ urls.py                 # 앱 내 모든 라우터를 한 곳에 모아 main.py로 전달
  │   └ views/
  │       ├ ai_views.py         # AI 챗봇의 핵심 API (스트리밍 텍스트 생성 등)
  │       └ home_views.py       # 테스트용 브라우저 UI 렌더링 라우터
  │
  ├ core/                       # 코어 설정
  │   └ config.py               # 서버 전역 설정값 및 환경 변수 로드 클래스
  │
  ├ learning/                   # 모델 파인튜닝 및 커스텀 에셋
  │   ├ .env.example            # 학습 전용 환경변수 템플릿
  │   ├ download_model.py       # 학습용 베이스 모델 다운로드 스크립트
  │   ├ push_model.py           # 학습/양자화가 끝난 모델을 HuggingFace에 업로드
  │   ├ quantize_model.py       # llama.cpp를 활용한 자동 GGUF 양자화 스크립트
  │   ├ model/                  # 학습용 베이스 원본 가중치 폴더
  │   └ quan/                   # 양자화가 완료된 파일들이 담기는 폴더
  │
  ├ model/                      # 서빙용 로컬 모델 저장소
  │   └ qwen2.5-7b-q5_k_m.gguf  # 챗봇용 메인 모델 가중치 파일 (다운로드 됨)
  │
  ├ schemas/                    # DTO (Data Transfer Object)
  │   └ ai_schemas.py           # Pydantic을 이용한 클라이언트 요청/응답 형식 검증
  │
  └ services/                   # 비즈니스 로직
      └ ai_service.py           # Ollama 백그라운드 엔진과 통신하는 싱글톤 서비스
```
