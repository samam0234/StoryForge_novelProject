"""프롬프트 템플릿 로더. 템플릿 원문은 이 폴더의 *.j2 파일에 둡니다."""
# 연결: services → render → *.j2 → 모델에 보낼 글
from pathlib import Path

from jinja2 import Environment, FileSystemLoader, StrictUndefined

# StrictUndefined라서 템플릿 변수를 빠뜨리면 빈칸으로 넘어가지 않고 오류가 납니다.
_env = Environment(
    loader=FileSystemLoader(Path(__file__).parent),
    undefined=StrictUndefined,
    trim_blocks=True,
    lstrip_blocks=True,
    keep_trailing_newline=False,
)


# 템플릿 이름(.j2 제외)과 값을 받아 완성된 프롬프트를 돌려줍니다.
def render(name: str, **context: object) -> str:
    return _env.get_template(f"{name}.j2").render(**context).strip()
