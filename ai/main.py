from fastapi import FastAPI
from api.urls import api_router

app = FastAPI(
    title="SecomiAI Server",
    description="Layered Architecture 기반의 AI 서버입니다."
)

# 전체 API 라우터 연결 (내부적으로 api/urls.py가 관리)
app.include_router(api_router)
