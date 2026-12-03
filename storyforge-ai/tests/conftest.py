import os

# 개발자의 .env가 ollama·anthropic이어도 회귀 테스트는 실제 모델을 부르지 않습니다.
# 환경 변수는 .env 파일보다 우선합니다.
os.environ["LLM_PROVIDER"] = "mock"

pytest_plugins = ("tests.orchestration",)
