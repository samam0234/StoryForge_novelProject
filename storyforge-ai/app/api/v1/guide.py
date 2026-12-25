# POST /internal/guide/chat: AI 가이드챗 답변
# 연결: GuideController → GuideService → AiServiceClient.guideChat → 이 파일 → services/guide_assistant.py
# 웹소켓으로 온 가이드챗은 live.py가 받아 같은 서비스를 부릅니다.
from fastapi import APIRouter, Depends

from app.api.dependencies import get_tasks
from app.services.orchestration import AiTaskOrchestrator
from app.models.schemas import GuideChatRequest, GuideChatResponse

router = APIRouter(prefix="/internal/guide", tags=["internal"])


@router.post("/chat", response_model=GuideChatResponse, response_model_by_alias=True)
async def chat(request: GuideChatRequest, tasks: AiTaskOrchestrator = Depends(get_tasks)) -> GuideChatResponse:
    return await tasks.guide(request)
