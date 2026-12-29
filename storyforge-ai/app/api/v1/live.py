"""브라우저 세션은 Spring Boot가 맡고, 이 소켓은 그 연결이 열려 있는 동안 요청을 여러 번 처리합니다."""
# 연결: 프론트 LiveChannel → Spring Boot LiveSessionHandler → AiLiveClient → 이 파일(/internal/ws)
import json
import logging

from fastapi import APIRouter, Depends, WebSocket, WebSocketDisconnect

from app.api.dependencies import get_tasks
from app.models.schemas import GuideChatRequest, ScoutRequest
from app.services.orchestration import AiTaskOrchestrator
from app.services.story_scout import scout

logger = logging.getLogger(__name__)
router = APIRouter(tags=["internal"])


# 연결 하나에서 요청을 온 순서대로 하나씩 처리합니다.
@router.websocket("/internal/ws")
async def live(websocket: WebSocket, tasks: AiTaskOrchestrator = Depends(get_tasks)) -> None:
    await websocket.accept()
    try:
        while True:
            raw = await websocket.receive_text()
            await _handle(websocket, tasks, raw)
    except WebSocketDisconnect:
        return
    except Exception:
        logger.exception("내부 웹소켓 세션이 끊겼습니다.")


# op에 따라 나눕니다: ping(연결 확인), guide(가이드챗), scout(장면 개척).
# 받은 id를 응답에 그대로 붙여 보내는 쪽이 짝을 맞춥니다. 요청 하나가 실패해도 연결은 유지합니다.
async def _handle(websocket: WebSocket, tasks: AiTaskOrchestrator, raw: str) -> None:
    message_id = None
    try:
        payload = json.loads(raw)
        op = payload.get("op")
        message_id = payload.get("id")
        if op == "ping":
            await websocket.send_json({"op": "pong", "id": message_id})
        elif op == "guide":
            request = GuideChatRequest.model_validate(payload)
            result = await tasks.guide(request)
            await websocket.send_json({"op": "guide", "id": message_id, **result.model_dump(by_alias=True)})
        elif op == "scout":
            request = ScoutRequest.model_validate(payload)
            result = await scout(tasks.llm, request)
            await websocket.send_json({"op": "scout", "id": message_id, **result.model_dump(by_alias=True)})
        else:
            await websocket.send_json({"op": "error", "id": message_id, "message": "알 수 없는 요청입니다."})
    except Exception:
        logger.exception("내부 웹소켓 요청을 처리하지 못했습니다.")
        await websocket.send_json({"op": "error", "id": message_id, "message": "요청을 처리하지 못했습니다."})
