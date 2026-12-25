"""AI 서버 조립. 모델 수명주기와 API를 연결하며 프로젝트 상태는 관리하지 않습니다."""
# 연결: main.py → create_app → api/orchestration(라우터·오류 응답), core/orchestration(모델 연결)
from contextlib import asynccontextmanager
import logging

from fastapi import FastAPI

from app.api.orchestration import register_api
from app.core.orchestration import llm_runtime, runtime_status


# 서버가 켜질 때 모델 연결을 준비(선택 시 예열)하고, 꺼질 때 닫습니다.
@asynccontextmanager
async def lifespan(_: FastAPI):
    async with llm_runtime():
        yield


# 서버 하나를 조립합니다. 테스트도 이 함수로 앱을 만들 수 있습니다.
def create_app() -> FastAPI:
    logging.basicConfig(level=logging.INFO)
    application = FastAPI(title="StoryForge AI Service", version="0.2.0", lifespan=lifespan)
    register_api(application)

    # 상태 확인용. 지금 쓰는 공급자와 모델 이름만 알려 줍니다.
    @application.get("/health")
    async def health() -> dict[str, str]:
        return runtime_status()

    return application
