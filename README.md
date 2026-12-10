# NBA-GM

## 로그인과 권한 (Spring Security)

세션 기반 로그인이다. 로그인하면 서버가 `JSESSIONID` 쿠키를 발급하고, 이후 요청은 이 쿠키로 사용자를 확인한다.

| 기능 | 비로그인 | USER | ADMIN |
|---|:-:|:-:|:-:|
| 조회 (GET) | O | O | O |
| 경기 진행, 트레이드 | X (401) | O | O |
| 선수 등록·수정·삭제 | X (401) | X (403) | O |

- 회원가입으로 만든 계정은 모두 USER다.
- ADMIN 계정은 환경변수로 만든다. `NBA_ADMIN_PASSWORD`를 지정하고 서버를 실행하면 `NBA_ADMIN_USERNAME`(기본 `admin`) 계정이 한 번 만들어진다.

  ```bash
  NBA_ADMIN_PASSWORD=원하는비밀번호 ./gradlew bootRun
  ```

### API

| 요청 | 설명 |
|---|---|
| `GET /api/auth/csrf` | CSRF 토큰 쿠키(`XSRF-TOKEN`) 발급, 204 |
| `POST /api/auth/signup` `{username, password}` | 회원가입, 201 `{id, username, role}` |
| `POST /api/auth/login` `{username, password}` | 로그인, 200 `{id, username, role}` + 세션 쿠키 |
| `GET /api/auth/me` | 현재 사용자, 비로그인이면 401 |
| `POST /api/auth/logout` | 로그아웃, 204 |

- 아이디는 영문·숫자·`_` 4~20자, 비밀번호는 8~64자. 비밀번호는 BCrypt로 저장한다.
- 오류는 기존과 같은 `{status, message}` 형식이다. 401 로그인 필요, 403 권한 없음 또는 CSRF 토큰 오류, 409 아이디 중복.

### CSRF

세션 쿠키는 브라우저가 자동으로 보내기 때문에, 다른 사이트가 사용자 몰래 요청을 보내는 것(CSRF)을 막아야 한다.
서버가 준 `XSRF-TOKEN` 쿠키 값을 쓰기 요청(POST/PUT/DELETE)의 `X-XSRF-TOKEN` 헤더에 담아 보내야 하고, 없거나 다르면 403이다.
쿠키는 서버 응답마다 없으면 새로 실리므로 보통 첫 조회 요청 때 받는다. 아직 없으면 `GET /api/auth/csrf`를 먼저 호출한다.
`frontend/src/api.js`의 `requestJson()`이 이 과정을 처리하므로, 화면 코드에서는 `requestJson('/api/auth/login', { body })`처럼 쓰면 된다.

```js
await fetch('/api/auth/csrf')   // 쿠키가 없을 때만
const token = document.cookie.match(/XSRF-TOKEN=([^;]+)/)?.[1]
fetch('/api/games', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': token },
  body: JSON.stringify({ homeTeamId: 1, awayTeamId: 2 })
})
```

- 프론트와 API는 같은 출처(`/api`)를 전제로 한다. 개발 중에는 Vite 프록시, 배포 때는 rewrite나 reverse proxy로 맞춘다.
- Swagger UI(`/swagger-ui.html`)는 쿠키의 토큰을 자동으로 헤더에 넣어 준다.

## 팀 로고 (파일 업로드·다운로드)

파일 내용은 서버 폴더(`NBA_UPLOAD_DIR`, 기본 `backend/uploads/`)에, 파일 정보(원래 이름, 저장 이름, 형식, 크기, 업로드 시각)는 DB `stored_file` 테이블에 저장한다. 팀은 `team.logo_file_id`로 자기 로고 파일을 가리킨다.

| 요청 | 권한 | 설명 |
|---|---|---|
| `POST /api/teams/{id}/logo` (multipart, `file`) | ADMIN | 업로드·교체. PNG/JPG, 2MB 이하 |
| `GET /api/teams/{id}/logo` | 누구나 | 이미지 표시. `?download=true`면 원래 이름으로 다운로드 |
| `DELETE /api/teams/{id}/logo` | ADMIN | 삭제 |
| `POST /api/league/saves/{id}/logo` (multipart, `file`) | 저장 주인 | 리그 게임에서 내 구단 로고 업로드·교체. 그 게임에서만 보인다 |
| `GET /api/league/saves/{id}/logo` | 저장 주인 | 내 구단 로고 이미지 |
| `DELETE /api/league/saves/{id}/logo` | 저장 주인 | 기본 로고로 되돌리기 |

- 팀 목록(`GET /api/teams`)의 `logoUrl`이 있으면 그 주소를 이미지로 쓰고, `null`이면 약자를 표시한다.
- 로고가 하나도 등록되지 않은 상태에서 서버를 시작하면 `NBA_LOGO_DIR`(기본 `backend/logos/`)의 `ATL.png`처럼 팀 약자 이름의 파일을 한 번 등록한다. 이후 관리자가 지운 로고는 다시 생기지 않는다.
- 팀 로고는 각 구단의 상표라서 저장소에 포함하지 않는다. `backend/logos/`와 `backend/uploads/`는 커밋되지 않는다.

## 배포 (Vercel + Render)

프론트는 Vercel, 백엔드는 Render(Docker), DB는 외부 MySQL 호환 DB를 쓴다. Vercel이 `/api` 요청을 Render로 넘기므로(`frontend/vercel.json`) 브라우저에서는 같은 출처라 세션 쿠키 로그인이 그대로 동작한다.

| 서비스 | 설정 |
|---|---|
| Render (Web Service) | Root Directory `backend`, Runtime Docker (`backend/Dockerfile`) |
| Vercel | Root Directory `frontend`. `vercel.json`의 rewrite 주소가 Render 서비스 주소와 같아야 한다 |

Render 환경변수

```
NBA_DB_URL=jdbc:mariadb://<호스트>:<포트>/<DB이름>?sslMode=trust
NBA_DB_USER=...
NBA_DB_PASSWORD=...
NBA_ADMIN_PASSWORD=...
NBA_SESSION_COOKIE_SECURE=true
SPRING_JPA_SHOW_SQL=false
```

- Render 무료 플랜은 재시작·재배포·슬립 때 업로드 파일이 지워진다. 시연 전에 `python3 scripts/upload_logos.py https://<배포주소>`로 `backend/logos/`의 로고를 다시 올린다.
- 15분 동안 요청이 없으면 백엔드가 잠들고, 다시 깨는 데 1분 정도 걸린다.

## 데이터 출처

초기 구단·선수 데이터(`backend/src/main/resources/seed/`)는 아래 공개 데이터를 `scripts/build_seed.py`로 가공해 만들었다. 능력치, 잠재력, 연봉은 원본에 없는 값으로, 스크립트가 기록을 바탕으로 계산한 게임용 수치다.

| 데이터 | 출처 | 라이선스 |
|---|---|---|
| 2018-19 시즌 로스터 (`rosters_2019.csv`) | [sportsdataverse-data](https://github.com/sportsdataverse/sportsdataverse-data) · [hoopR](https://github.com/sportsdataverse/hoopR-nba-data) | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| 2018-19 선수 시즌 기록 (`player_season_stats_2019.csv`) | [sportsdataverse-data](https://github.com/sportsdataverse/sportsdataverse-data) · [hoopR](https://github.com/sportsdataverse/hoopR-nba-stats-data) | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| RAPTOR 선수 지표 (`modern_RAPTOR_by_player.csv`) | [FiveThirtyEight](https://github.com/fivethirtyeight/data/tree/master/nba-raptor) | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |

시드 데이터를 다시 만들려면 저장소 루트에서 `python3 scripts/build_seed.py`를 실행한다.
