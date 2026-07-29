import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI

from chat.router import router as chat_router
from core.config import ENABLE_TEST_UI
from core.database import close_db_pool, init_db_pool
from documents.router import router as documents_router
from meetings.router import router as meetings_router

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
    description="기능별(chat / meetings / documents) 패키지로 나뉜 AI 게이트웨이 서버입니다.",
    lifespan=lifespan,
)


@app.get("/health", include_in_schema=False)
async def health_check():
    return {"status": "ok"}


app.include_router(chat_router)
app.include_router(meetings_router)
app.include_router(documents_router)

# 테스트용 브라우저 UI는 인증 없이 DB에 접근되므로 개발 환경에서만 등록한다.
if ENABLE_TEST_UI:
    from dev.tester import router as tester_router

    app.include_router(tester_router)
