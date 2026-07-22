from fastapi import APIRouter
from api.views import home_views, ai_views

api_router = APIRouter()

# 각각의 뷰에 등록된 라우터들을 모아줍니다
api_router.include_router(home_views.router)
api_router.include_router(ai_views.router, tags=["AI"])
