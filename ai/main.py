import logging
from contextlib import asynccontextmanager
from fastapi import FastAPI
from api.urls import api_router
from core.database import init_db_pool, close_db_pool

logger = logging.getLogger("main")


@asynccontextmanager
async def lifespan(app: FastAPI):
    # 서버 기동 시 DB 커넥션 풀 생성 시도.
    # DB가 아직 없더라도 서버는 기동하고(DB 미사용 기능은 동작), 실제 DB 요청 시 재연결을 시도한다.
    try:
        await init_db_pool()
    except Exception as e:
        logger.warning("기동 시 DB 연결 실패 (첫 DB 요청 시 재시도): %s", e)
    yield
    await close_db_pool()


app = FastAPI(
    title="SecomeAI Server",
    description="Layered Architecture 기반의 AI 서버입니다.",
    lifespan=lifespan,
)


@app.get("/health", include_in_schema=False)
async def health_check():
    return {"status": "ok"}


# 전체 API 라우터 연결 (내부적으로 api/urls.py가 관리)
app.include_router(api_router)
