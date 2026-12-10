"""backend/logos/ 의 팀 로고를 배포된 서버에 관리자 계정으로 올린다.

사용법: python3 scripts/upload_logos.py https://배포주소
비밀번호는 NBA_ADMIN_PASSWORD 환경변수나 입력 프롬프트로 받는다.
"""
import getpass
import http.cookiejar
import json
import os
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

LOGO_DIR = Path(__file__).resolve().parent.parent / "backend" / "logos"
TYPES = {".png": "image/png", ".jpg": "image/jpeg", ".jpeg": "image/jpeg"}


class Client:
    def __init__(self, base):
        self.base = base.rstrip("/")
        self.jar = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jar))

    def token(self):
        if not any(c.name == "XSRF-TOKEN" for c in self.jar):
            self.opener.open(self.base + "/api/auth/csrf", timeout=120)
        return next(c.value for c in self.jar if c.name == "XSRF-TOKEN")

    def send(self, method, path, body=None, content_type="application/json"):
        headers = {"Content-Type": content_type} if body is not None else {}
        if method != "GET":
            headers["X-XSRF-TOKEN"] = self.token()
        request = urllib.request.Request(self.base + path, data=body, headers=headers, method=method)
        try:
            with self.opener.open(request, timeout=120) as response:
                return response.status, response.read()
        except urllib.error.HTTPError as error:
            return error.code, error.read()


def multipart(path):
    boundary = uuid.uuid4().hex
    head = (f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{path.name}"\r\n'
            f"Content-Type: {TYPES[path.suffix.lower()]}\r\n\r\n").encode()
    return head + path.read_bytes() + f"\r\n--{boundary}--\r\n".encode(), f"multipart/form-data; boundary={boundary}"


def main():
    if len(sys.argv) != 2:
        sys.exit("사용법: python3 scripts/upload_logos.py https://배포주소")
    client = Client(sys.argv[1])
    username = os.environ.get("NBA_ADMIN_USERNAME", "admin")
    password = os.environ.get("NBA_ADMIN_PASSWORD") or getpass.getpass(f"{username} 비밀번호: ")
    status, _ = client.send("POST", "/api/auth/login",
                            json.dumps({"username": username, "password": password}).encode())
    if status != 200:
        sys.exit(f"로그인 실패 ({status})")

    status, body = client.send("GET", "/api/teams")
    teams = {team["abbreviation"]: team["id"] for team in json.loads(body)}
    files = {}
    for path in sorted(LOGO_DIR.iterdir()) if LOGO_DIR.is_dir() else []:
        if path.suffix.lower() in TYPES:
            files.setdefault(path.stem.upper(), path)

    uploaded, failed = 0, []
    for code, team_id in sorted(teams.items()):
        path = files.get(code)
        if path is None:
            failed.append(f"{code}: 파일 없음")
            continue
        body, content_type = multipart(path)
        status, response = client.send("POST", f"/api/teams/{team_id}/logo", body, content_type)
        if status == 200:
            uploaded += 1
        else:
            failed.append(f"{code}: {status} {response[:80].decode(errors='replace')}")

    print(f"로고 {uploaded}/{len(teams)}개 업로드")
    for line in failed:
        print("  실패", line)
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
