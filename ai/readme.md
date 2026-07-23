# Secome AI API 서버 파이프라인 가이드

본 리포지토리의 `ai` 폴더는 **Secome (스마트 회의 및 협업 플랫폼)**의 AI 기능을 담당하는 **FastAPI 기반 경량화 게이트웨이 서버**입니다. 
무거운 로컬 GPU 연산을 분리하고 외부 LLM(GMS API)을 활용하여 빠르고 안정적으로 작동합니다.

## 1. 서버 환경 설정 및 로컬 실행 방법

### 1.1. 환경 변수 세팅
프로젝트 최상단(`.env`)에 발급받은 GMS API 키를 기입해야 합니다.
```env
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
*   **기본 포트 번호:** `7777`
*   **Swagger 문서:** `http://127.0.0.1:7777/docs`
*   **종합 API 테스트 UI:** `http://127.0.0.1:7777/ai/test-all`

## 2. 제공하는 핵심 API 명세 (회의 비서 3종 + 실시간 Q&A)

AI 서버는 백엔드(Spring Boot)와 연동되어 다음 4개의 핵심 엔드포인트를 제공합니다. 모든 엔드포인트는 JSON으로 요청받고 응답합니다. (자세한 JSON 스펙은 `backend_api_requirements.md`를 참고하세요.)

### ① 사전 회의록 생성 API (`POST /api/ai/meetings/pre-generate`)
*   **역할:** 회의 시작 전, 회의 목적과 식순, 참고 문서를 바탕으로 참석자들이 읽을 가이드라인(사전 회의록) 생성

### ② 식순(분기) 별 실시간 STT 요약 API (`POST /api/ai/meetings/section-summary`)
*   **역할:** 회의 진행 중, 특정 식순(Section)이 종료되었을 때 해당 구간의 STT 대화 내용을 1~2문장으로 간결하게 중간 요약

### ③ 최종 회의록 자동 생성 API (`POST /api/ai/meetings/final-summary`)
*   **역할:** 회의 종료 후, 누적된 식순별 요약 결과와 전체 STT 스크립트, 참고 문서를 종합하여 완벽한 기획서 형태의 최종 회의록 생성

### ④ 회의 중 실시간 질의응답 (RAG) API (`POST /api/ai/chat/completions`)
*   **역할:** 회의 도중 참석자가 "이 단어가 무슨 뜻이야?" 등을 물어봤을 때, 과거 대화 내용(STT)과 사전 회의록을 문맥(Context)으로 삼아 실시간으로 답변 (챗봇 형태 반환)

## 3. 전체 폴더 및 파일 구조 (Layered Architecture)

```text
ai/
  ├ .env
  ├ Dockerfile                  # FastAPI 웹 서버 전용 컨테이너
  ├ main.py                     # FastAPI 애플리케이션 진입점
  ├ requirements.txt
  │
  ├ api/
  │   └ views/
  │       ├ ai_views.py         # 회의 비서 4대 핵심 API 라우터
  │       └ home_views.py       # 테스트용 브라우저 UI 렌더링 라우터 (/ai/test-all)
  │
  ├ core/
  │   └ config.py               # 서버 전역 설정값 및 환경 변수 로드 (GMS API 키 등)
  │
  ├ schemas/
  │   └ ai_schemas.py           # Pydantic을 이용한 클라이언트 JSON 입출력 형식 검증 (DTO)
  │
  ├ services/
  │   └ ai_service.py           # 프롬프트 조립 및 GMS(외부 LLM) API 통신 비즈니스 로직
  │
  └ gpu_setup/                  # (격리됨) 사내 구축용 GPU 로컬 모델 및 파인튜닝 스크립트 백업
```

## 4. (참고) 로컬 GPU 모델 가중치 관리 가이드

> **주의:** 이 스크립트들은 `ai/gpu_setup/` 폴더에 완전 격리되어 있습니다. API 게이트웨이만 구동할 때는 필요하지 않으며, 자체 GPU 서버에서 로컬 모델을 구동하거나 학습(Fine-tuning)시킬 때만 사용합니다.

*   `gpu_setup/download_model.py`: 서빙용 메인 가중치 다운로드
*   `gpu_setup/learning/`: 파인튜닝 및 양자화 스크립트 모음