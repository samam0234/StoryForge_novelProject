"""v1 내부 API의 경로·그룹을 조립합니다. 개별 파일은 HTTP 입출력만 담당합니다."""
# 연결: api/orchestration.register_api → create_router → 아래 라우터들
from fastapi import APIRouter

from app.api.v1 import bible, chapter, guide, live, outline, package


def create_router() -> APIRouter:
    router = APIRouter()
    # Bible·Outline·챕터는 /internal/generate 아래에 모읍니다. 나머지는 각 파일이 자기 경로를 정합니다.
    generation = APIRouter(prefix="/internal/generate", tags=["internal"])
    for route in (bible.router, outline.router, chapter.router):
        generation.include_router(route)
    router.include_router(generation)
    router.include_router(guide.router)
    router.include_router(package.router)
    router.include_router(live.router)
    return router
