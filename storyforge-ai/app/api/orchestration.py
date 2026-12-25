"""HTTP 계층의 라우터와 AI 오류 응답 계약을 등록합니다."""
# 연결: app/orchestration.create_app → 이 파일 → api/v1/orchestration.create_router
from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.api.v1.orchestration import create_router
from app.core.llm import LLMError
from app.core.ollama import LLMBusyError


# 모델 오류의 공통 응답. 추론 자리가 없으면 503과 Retry-After, 그 밖의 실패는 502입니다.
# Spring Boot의 AiServiceClient가 받아 사용자용 오류로 바꿉니다. 시작된 SSE의 오류는 chapter.py가 따로 보냅니다.
async def llm_error(_: Request, error: Exception) -> JSONResponse:
    busy = isinstance(error, LLMBusyError)
    return JSONResponse(status_code=503 if busy else 502, content={"detail": str(error)},
                        headers={"Retry-After": "5"} if busy else None)


# LLMError를 등록하면 하위 클래스인 LLMBusyError도 함께 처리됩니다.
def register_api(application: FastAPI) -> None:
    application.include_router(create_router())
    application.add_exception_handler(LLMError, llm_error)
