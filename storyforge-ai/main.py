"""AI 서버 정식 ASGI 진입점: 서비스 루트에서 uvicorn main:app으로 실행합니다."""
# 연결: uvicorn main:app → 이 파일 → app/orchestration.create_app. 부르는 쪽은 Spring Boot(AiServiceClient, AiLiveClient)뿐입니다.
# 요청 흐름: api/v1(HTTP·SSE·웹소켓) → services/orchestration(작업 순서) → 개별 서비스 → core(언어 모델)
from app.orchestration import create_app

app = create_app()
