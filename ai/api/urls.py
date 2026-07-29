from fastapi import APIRouter
from api.views import home_views, ai_views
from core.config import ENABLE_TEST_UI

api_router = APIRouter()

# 테스트용 브라우저 UI는 운영 환경에서 인증 없이 DB에 접근되지 않도록 개발 환경에서만 등록
if ENABLE_TEST_UI:
    api_router.include_router(home_views.router)

api_router.include_router(ai_views.router, tags=["AI"])
