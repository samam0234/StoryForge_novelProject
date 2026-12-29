"""요청별 작업 조정기를 프로세스의 공통 LLM 클라이언트에 연결합니다."""
# 연결: api/v1의 각 라우터(Depends) → get_tasks → AiTaskOrchestrator
from fastapi import Depends

from app.core.llm import LLMClient
from app.core.orchestration import get_llm
from app.services.orchestration import AiTaskOrchestrator


# 조정기는 요청마다 새로 만들지만 모델 클라이언트(연결 풀)는 하나를 함께 씁니다.
def get_tasks(llm: LLMClient = Depends(get_llm)) -> AiTaskOrchestrator:
    return AiTaskOrchestrator(llm)
