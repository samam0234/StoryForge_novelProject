# POST /internal/generate/bible: Story Bible 초안 생성
# 연결: BibleController → PipelineOrchestrator → AiServiceClient.generateBible → 이 파일 → services/bible_generator.py
from fastapi import APIRouter, Depends

from app.api.dependencies import get_tasks
from app.services.orchestration import AiTaskOrchestrator
from app.models.schemas import BibleGenerateRequest, BibleGenerateResponse

router = APIRouter()


@router.post("/bible", response_model=BibleGenerateResponse, response_model_by_alias=True)
async def bible(request: BibleGenerateRequest, tasks: AiTaskOrchestrator = Depends(get_tasks)) -> BibleGenerateResponse:
    return await tasks.generate_bible(request)
