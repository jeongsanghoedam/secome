# 프로젝트 세부 계획

## 1. 서버 환경 설정 및 로컬 실행 방법

현재 AI 서버는 로컬 Ollama 모델 대신 외부 GMS API(외부 LLM)를 활용하여 구동됩니다. 서버를 띄우기 위해서는 다음 과정을 진행해 주세요.

### 1.1. 환경 변수 세팅
프로젝트 최상단(`S15P11E105`)에 있는 `.env` 파일에 발급받은 GMS API 키를 기입해야 합니다.
```env
# S15P11E105/.env
GMS_KEY=your_gms_api_key_here
```

### 1.2. 필수 패키지 설치
`ai` 폴더로 이동하여 파이썬 의존성 패키지를 설치합니다.
```bash
cd ai
pip install -r requirements.txt
```

### 1.3. 서버 실행
FastAPI 개발용 서버(Uvicorn)를 구동합니다.
```bash
uvicorn main:app --reload --port 7777
```
*   **기본 포트 번호:** `7777` (기본 설정)
*   **접속 확인:** 웹 브라우저에서 `http://127.0.0.1:7777/docs` 로 접속하시면 Swagger API 문서를 확인하실 수 있습니다.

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

---

## 7. 서비스 개요 및 RAG 도입 아이디어 (Secome 프로젝트)

### 7.1. 프로젝트 서비스 분석 결과
**Secome** 프로젝트는 회의(Meeting)와 프로젝트 관리(Project Management)를 결합한 **AI 기반 스마트 회의 및 협업 플랫폼**.
- **핵심 기능:** 실시간 STT를 통한 회의 기록, 회의록 자동 요약, 프로젝트 문서 및 참여 멤버 관리, 회의 중 실시간 AI 질의응답
- **AI의 역할:** 
  - **진행 중:** Qwen2.5 모델이 회의 중 발생하는 질문에 실시간 피드백 제공 -> RAG를 통해 사내 문서 기반으로 문서 검색 기능, 용어질문 외부 llm에 요청
  - **종료 후:** 회의 STT 스크립트와 참조 문서(`MeetingReferenceDocument`)를 종합하여 체계적인 회의록 및 기획서 자동 생성 ->외부 llm에 생성 요청

### 7.2. 수정된 AI 역할에 맞춘 RAG 챗봇 활용 시나리오
현재 준비 중인 AI 스택(FastAPI, Ollama/Qwen, `BAAI/bge-m3` 임베딩)과 외부 LLM을 분리하여 각자의 강점을 살리는 시나리오입니다.

1. **회의 중 실시간 사내 문서 검색 (RAG + Qwen2.5)**
   - **개요:** 회의 중 "이전에 작성한 기획서 A에서 이 부분 어떻게 결정했었지?" 같은 프로젝트 특화 질문이 들어오면, 챗봇이 사내 문서(`Document`)나 이전 회의록(`Meeting`)을 벡터 검색(RAG)합니다.
   - **방식:** 로컬 Qwen2.5 모델이 검색된 컨텍스트를 바탕으로 사내 정보를 유출 없이 안전하고 빠르게 요약해 제공합니다.

2. **회의 중 일반 용어 및 외부 지식 응답 (외부 LLM)**
   - **개요:** 회의 중 "이 기술 스택의 장단점이 뭐야?"와 같이 범용적이고 방대한 지식이 필요한 용어/개념 질문이 발생할 수 있습니다.
   - **방식:** 사내 문서 검색(RAG)을 거치지 않고 질문을 외부 LLM(GPT-4o 등)으로 라우팅하여, 고품질의 지식을 실시간으로 제공받습니다.

3. **종료 후 외부 LLM 기반 통합 요약 (Post-Meeting)**
   - **개요:** 회의가 종료되면 산발적인 대화 내용과 첨부된 자료를 모아 하나의 정돈된 기획서나 회의록으로 만들어야 합니다.
   - **방식:** 생성된 전체 STT 스크립트와 참조 문서(`MeetingReferenceDocument`)를 종합하여 추론 능력이 뛰어난 외부 LLM에 전달, 완성도 높은 문서를 자동 생성합니다.

---

## 8. 핵심 기능 기반 AI 시스템 구조 및 흐름 (Architecture & Flow)

7.1에서 정의된 AI의 역할(진행 중/종료 후)을 달성하기 위한 구체적인 시스템 파이프라인 구조입니다.

### 8.1. 실시간 STT를 통한 회의 기록
*   **음성 스트리밍:** 클라이언트(웹/앱)에서 회의 중 발생하는 음성 데이터를 실시간으로 스트리밍 전송
*   **STT 변환:** STT 엔진(예: Whisper 등)을 통해 음성을 텍스트로 실시간 변환
*   **저장 및 동기화:** 변환된 텍스트 스크립트는 백엔드를 거쳐 실시간으로 참가자 화면에 브로드캐스팅되며, DB(PostgreSQL)에 누적 저장

### 8.2. 회의 중 실시간 AI 질의응답 (RAG & 외부 LLM 라우팅)
회의 중 챗봇에게 질문이 들어오면, **질문 분석 및 라우팅(Router)** 로직이 동작합니다.
*   **사내 프로젝트 문서 검색 (RAG + 내부 LLM):** 
    1. 질문을 `bge-m3`로 임베딩하여 Vector DB(pgvector)에서 관련 프로젝트 문서나 이전 회의록을 검색
    2. 로컬의 `Qwen2.5` 모델에 검색된 내용을 컨텍스트로 주입하여 보안이 유지되는 답변 생성
*   **일반 용어 질문 (외부 LLM):** 
    1. 프로젝트 무관/일반 지식 질문으로 판별될 경우 RAG 과정을 생략
    2. 외부 LLM API(GPT-4o, Claude 등)에 직접 질의하여 고품질 답변을 받아 화면에 제공

### 8.3. 회의 종료 후 회의록/기획서 자동 생성 (외부 LLM)
*   **데이터 취합:** 회의 종료 시, 해당 세션의 **전체 STT 스크립트**와 연결된 **참조 문서(`MeetingReferenceDocument`)**를 모두 취합
*   **생성 요청:** 문맥 추론과 문서 구조화 능력이 압도적인 **외부 LLM**으로 취합된 데이터를 전송하여 요약 및 생성 요청
*   **결과물 저장:** Action Item, 결정 사항 등이 정리된 체계적인 회의록/기획서를 반환받아 DB에 저장

### 8.4. 프로젝트 문서 및 지식 베이스(Vector DB) 관리
*   **CRUD 관리:** Spring Boot 백엔드에서 사용자 및 문서(`Document`), 회의(`Meeting`) 엔티티 관리
*   **문서 임베딩 파이프라인:** 새로운 기획서/문서가 업로드되거나 회의록이 생성될 때마다 AI 서버로 이벤트 전달
*   **벡터화 및 동기화:** AI 서버는 텍스트를 Chunking 후, `BAAI/bge-m3` 모델로 임베딩하여 DB(pgvector)에 실시간 반영(Upsert)함으로써 사내 문서 검색(RAG)의 정확도 유지


챗봇 경량화 모델 gpt-4.1-nano
```
curl "https://gms.ssafy.io/gmsapi/api.openai.com/v1/chat/completions" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $GMS_KEY" \
  -d '{
    "model": "gpt-4.1-nano",
    "messages": [
      {
        "role": "system",
        "content": "Answer in Korean"
      },
      {
        "role": "user",
        "content": "Summarize the 2024 total production data."
      }
    ],
    "max_tokens": 4096,
    "temperature": 0.3
  }'
  ```

  요약 llm gpt-5

  ```
  curl "https://gms.ssafy.io/gmsapi/api.openai.com/v1/chat/completions" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $GMS_KEY" \
  -d '{
    "model": "gpt-5",
    "messages": [
      {
        "role": "developer",
        "content": "Answer in Korean"
      },
      {
        "role": "user",
        "content": "Summarize the 2024 total production data."
      }
    ]
  }'
  ```