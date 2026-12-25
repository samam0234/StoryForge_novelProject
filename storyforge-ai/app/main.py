"""기존 app.main:app 경로 호환. 루트 main.py의 동일 서버 인스턴스를 사용합니다."""
# 새 서버를 만들지 않습니다. 어느 명령으로 실행해도 같은 앱이 뜹니다.
from main import app as app, create_app as create_app
