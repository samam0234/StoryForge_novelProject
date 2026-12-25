# POST /internal/generate/outline: 확정된 Bible로 챕터별 줄거리 생성
# 연결: OutlineController → PipelineOrchestrator → AiServiceClient.generateOutline → 이 파일 → services/outline_generator.py
from fastapi import APIRouter, Depends

from app.api.dependencies import get_tasks
from app.services.orchestration import AiTaskOrchestrator
from app.models.schemas import OutlineGenerateRequest, OutlineGenerateResponse

router = APIRouter()


@router.post("/outline", response_model=OutlineGenerateResponse, response_model_by_alias=True)
async def outline(request: OutlineGenerateRequest, tasks: AiTaskOrchestrator = Depends(get_tasks)) -> OutlineGenerateResponse:
    return await tasks.generate_outline(request)
