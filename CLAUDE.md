# mood-api (백엔드)

## 프로젝트
- 취업용 개인 포트폴리오: **하루 한 장의 사진 + 그날의 감정을 기록하고 다른 사람이 볼 수 있는 SNS**.
- 지원 직군: 일반 웹 백엔드/풀스택.
- 구성: 백엔드 `D:\projects\mood-api` (이 레포), 프론트 `D:\projects\mood-web` (Vite + React + TS).
- GitHub: https://github.com/byun970/mood-api, https://github.com/byun970/mood-web (둘 다 Public)

## 기술 스택
- Java 21 (Temurin), Spring Boot 4.2.0, Gradle
- Spring Web, Security, Data JPA, Validation, Data Redis, Actuator, Lombok
- MySQL 8.4, Redis 7 (docker compose)
- 패키지 루트: `com.mood.api` (기능별 패키지, 예: `com.mood.api.user`)

## 사용자와 작업하는 방식 (중요)
- 사용자는 **Spring/Java를 거의 처음** 접한다. 직접 코드를 짜기 어렵다고 했다.
- 한 번에 크게 만들지 말고 **작은 조각(엔티티 -> 회원가입 -> 로그인 -> JWT)** 으로 나눠서 진행한다.
- 코드를 쓸 때마다 **왜 그렇게 짰는지 쉬운 말로 설명**한다 (식당 비유: Controller=홀, Service=요리사, Repository=창고).
- 면접에서 본인 말로 설명할 수 있어야 하므로, 각 조각마다 쉬운 "직접 해볼 숙제"를 하나씩 남긴다.
- 컴파일/실행으로 동작을 확인한 뒤 다음으로 넘어간다. 한국어로 답한다.
- 공개 레포이므로 **비밀번호/JWT 시크릿/API 키를 커밋하지 않는다** (환경변수, `.env.example` 사용). 현재 `application.yml`의 `mood/mood`는 로컬 전용 값이다.
- 커밋/푸시는 사용자가 요청할 때만 한다.

## 진행 상황
- [x] 개발환경: JDK 21, Docker Desktop(WSL2), MySQL/Redis 컨테이너, gh CLI 로그인(byun970)
- [x] 레포 2개 생성 및 첫 커밋 푸시
- [x] `User` 엔티티, `UserRepository` (email/nickname 중복 확인 메서드)
- [x] 회원가입 API (Controller, Service, BCrypt, SecurityConfig, GlobalExceptionHandler) — POST /api/users/signup
- [ ] 로그인 + JWT, Spring Security 설정 <- 다음
- [ ] 기록(사진+감정) CRUD, 하루 1개 제한(user_id + 날짜 유니크, KST)
- [ ] 피드(커서 기반), 팔로우, 공감, 댓글
- [ ] 감정 통계(Redis 캐시), 테스트(Testcontainers), 배포(CI/CD)

## 알려진 이슈/결정
- **MinIO 보류**: 공식 Docker 이미지가 Docker Hub/quay에서 pull 불가. 사진 업로드 구현 시 대체재(RustFS, SeaweedFS 등) 선택. `docker-compose.yml`에 TODO 주석 있음.
- Spring Boot 4.x는 3.x 자료와 패키지/설정이 다를 수 있다. 막히면 3.x 하향도 가능.
- 이 PC에서 새 터미널은 JDK 21이 기본. 열려 있던 셸은 JDK 11일 수 있으니 `java -version` 확인.

## 자주 쓰는 명령
```
docker compose up -d      # MySQL, Redis 켜기 (mood-api 폴더)
./gradlew bootRun         # 백엔드 실행 (localhost:8080)
./gradlew compileJava     # 컴파일 확인
# 프론트: mood-web 폴더에서 npm run dev (localhost:5173, /api -> 8080 프록시)
```
