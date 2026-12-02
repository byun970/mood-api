# 02. 로그인 + JWT

> mood-api 학습 노트 · 2026-12-02
> 목표: 로그인하면 JWT(손목밴드)를 발급하고, 이후 요청은 토큰으로 "누구인지" 확인한다.

---

## 0. 큰 그림: 놀이공원 손목밴드

| 놀이공원 | JWT |
|---|---|
| 매표소에서 신분 확인 | `POST /api/users/login` (이메일/비밀번호 확인) |
| 손목밴드 채워주기 | JWT 발급 |
| 위조 방지 도장 | 서명 (시크릿 키) |
| 놀이기구 입구에서 밴드 확인 | `JwtAuthenticationFilter` |
| 밴드 유효기간 | `exp` (1시간) |

- 서버는 손님을 **기억하지 않는다 (STATELESS)**. 매 요청마다 손목밴드만 보고 판단한다.
- 그래서 서버를 여러 대로 늘려도 아무 서버나 토큰을 검사할 수 있다.

### 전체 흐름

```
[로그인]
POST /api/users/login {"email", "password"}
  → UserService.login
      ├ findByEmail → 없으면 401
      ├ passwordEncoder.matches → 틀리면 401
      └ jwtProvider.createToken(userId)
  ← 200 {"accessToken": "eyJ..."}

[이후 요청]
GET /api/users/me
Authorization: Bearer eyJ...
  → JwtAuthenticationFilter
      ├ 토큰 진짜 → SecurityContext에 "회원 1번" 기록
      └ 없음/가짜/만료 → 기록 안 함
  → SecurityConfig 규칙: /me는 로그인 필요
      ├ 기록 있음 → Controller로 통과
      └ 기록 없음 → 401
  → UserController.me(@AuthenticationPrincipal Long userId)
  ← 200 {"id":1, "email":"...", "nickname":"..."}
```

### 오늘 추가/변경된 파일

```
.env                     # 시크릿 키 (내 PC에만! .gitignore)
.env.example             # 견본 (깃허브에 올림)
build.gradle             # jjwt 추가
application.yml          # .env 읽기, jwt 설정

com.mood.api
├── auth/
│   ├── JwtProvider.java                # 손목밴드 발급기 (만들기/읽기)
│   └── JwtAuthenticationFilter.java    # 요청마다 손목밴드 검사
├── config/SecurityConfig.java          # 필터 등록, 401 응답, login 허용
├── common/GlobalExceptionHandler.java  # BadCredentials → 401
└── user/
    ├── UserRepository.java             # findByEmail 추가
    ├── UserService.java                # login, getMe 추가
    ├── UserController.java             # /login, /me 추가
    └── dto/
        ├── LoginRequest.java
        ├── LoginResponse.java
        └── MeResponse.java

test/.../auth/JwtProviderTest.java      # 첫 테스트 코드
```

---

## 1. JWT 라이브러리 + 시크릿 키 설정

### build.gradle

```gradle
implementation 'io.jsonwebtoken:jjwt-api:0.12.6'
runtimeOnly 'io.jsonwebtoken:jjwt-impl:0.12.6'
runtimeOnly 'io.jsonwebtoken:jjwt-jackson:0.12.6'
```

- `api`: 코드에서 직접 씀 → `implementation`
- `impl`, `jackson`: 실행할 때만 필요 → `runtimeOnly`

### 시크릿 키는 절대 깃허브에 올리지 않는다

| 파일 | 내용 | 깃허브 |
|---|---|---|
| `.env` | `JWT_SECRET=진짜키` | ❌ `.gitignore`에 추가 |
| `.env.example` | `JWT_SECRET=change-me-base64-64bytes` | ✅ 안내용 견본 |
| `application.yml` | `secret: ${JWT_SECRET}` | ✅ 값이 아니라 "가져다 써"라는 표시 |

> 순서 중요: `.gitignore`에 `.env`를 **먼저** 넣고 `.env`를 만든다.

### 키 만들기 (PowerShell)

```powershell
$b = New-Object byte[] 64; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

- 64바이트(512비트) 랜덤 → Base64 글자로 변환 (88글자)
- HMAC 서명은 최소 256비트 필요. 64바이트라 jjwt가 **HS512**를 자동 선택했다.

### application.yml

```yaml
spring:
  config:
    import: optional:file:.env[.properties]   # .env를 설정 파일처럼 읽기
  ...

jwt:
  secret: ${JWT_SECRET}
  expiration-ms: 3600000   # 1시간
```

- `optional:` → `.env`가 없어도 에러 안 남
- `${...}` → 다른 곳(여기선 .env)에 있는 값을 가져다 씀

---

## 2. JwtProvider — 손목밴드 발급기

```java
@Component
public class JwtProvider {

  private final SecretKey key;
  private final long expirationMs;

  public JwtProvider(
      @Value("${jwt.secret}") String secret,
      @Value("${jwt.expiration-ms}") long expirationMs) {
    this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    this.expirationMs = expirationMs;
  }

  public String createToken(Long userId) {
    Date now = new Date();
    Date expiry = new Date(now.getTime() + expirationMs);

    return Jwts.builder()
        .subject(String.valueOf(userId))
        .issuedAt(now)
        .expiration(expiry)
        .signWith(key)
        .compact();
  }

  public Long getUserId(String token) {
    String subject = Jwts.parser()
        .verifyWith(key)
        .build()
        .parseSignedClaims(token)
        .getPayload()
        .getSubject();
    return Long.valueOf(subject);
  }
}
```

| 코드 | 뜻 |
|---|---|
| `@Component` | Spring이 관리하는 부품 → 다른 곳에서 주입받아 씀 |
| `@Value("${jwt.secret}")` | yml 값 가져오기 |
| `Decoders.BASE64.decode` | 글자로 된 키 → 원래 바이트로 |
| `Keys.hmacShaKeyFor` | 바이트 → 서명 키(도장) |
| `.subject()` | 토큰 주인 = 회원 번호 |
| `.issuedAt()` / `.expiration()` | 발급/만료 시각 |
| `.signWith(key)` | 도장 찍기 |
| `.verifyWith(key)` | 같은 키로 도장 검사. 가짜면 `JwtException`, 만료면 `ExpiredJwtException` |

### JWT의 생김새

```
eyJhbGciOiJIUzUxMiJ9 . eyJzdWIiOiIxIiwiaWF0Ijo... . KX3eUjFjM11SLas...
      HEADER                   PAYLOAD                  SIGNATURE
   {"alg":"HS512"}     {"sub":"1","iat":...,"exp":...}     도장
```

실제로 발급된 토큰의 PAYLOAD:
```json
{"sub":"1","iat":1796190241,"exp":1796193841}
```
→ `exp - iat = 3600초 = 1시간` ✔

### ⚠️ 핵심: JWT는 "암호화"가 아니라 "서명"이다

- PAYLOAD는 Base64일 뿐이라 **누구나 읽을 수 있다** (jwt.io에 붙여넣으면 보임).
- 도장의 역할은 "못 읽게"가 아니라 **"못 고치게"**.
- 그래서 **비밀번호, 개인정보는 절대 토큰에 넣지 않는다.**
- 내용을 바꾸면 도장이 안 맞아서 서버가 거부한다.

---

## 3. 첫 테스트 코드 — JwtProviderTest

```java
class JwtProviderTest {

  private static final String SECRET = Base64.getEncoder()
      .encodeToString("test-secret-key-for-junit-only-0123456789abcdef".getBytes());
  private static final String OTHER_SECRET = Base64.getEncoder()
      .encodeToString("another-secret-key-totally-different-987654321".getBytes());

  @Test
  void 토큰을_만들고_읽으면_같은_회원번호가_나온다() {
    JwtProvider provider = new JwtProvider(SECRET, 3600000);
    String token = provider.createToken(1L);
    assertThat(provider.getUserId(token)).isEqualTo(1L);
  }

  @Test
  void 다른_키로_만든_토큰은_거부된다() {
    JwtProvider fake = new JwtProvider(OTHER_SECRET, 3600000);
    JwtProvider real = new JwtProvider(SECRET, 3600000);
    String fakeToken = fake.createToken(1L);
    assertThrows(JwtException.class, () -> real.getUserId(fakeToken));
  }

  @Test
  void 만료된_토큰은_거부된다() {
    JwtProvider provider = new JwtProvider(SECRET, -1000);
    String token = provider.createToken(1L);
    assertThrows(ExpiredJwtException.class, () -> provider.getUserId(token));
  }
}
```

| 코드 | 뜻 |
|---|---|
| `@Test` | 테스트 메서드 |
| `assertThat(A).isEqualTo(B)` | A == B 여야 통과 |
| `assertThrows(예외, 코드)` | 코드 실행 시 그 예외가 **터져야** 통과 |

- **위치**: `src/test/java/...` (진짜 코드는 `src/main/java/...`)
- **Spring 없이** 테스트 가능 → 생성자로 값을 직접 넣을 수 있어서. **생성자 주입의 장점.**
- 실행: `.\gradlew test --tests "com.mood.api.auth.JwtProviderTest"`

---

## 4. 로그인 API

### UserRepository

```java
Optional<User> findByEmail(String email);
```

- `Optional` = 있을 수도 없을 수도 있는 상자. `null` 대신 써서 "비어 있을 수 있음"을 타입으로 드러낸다.

### DTO

```java
public record LoginRequest(
    @NotBlank @Email String email,
    @NotBlank String password
) {}

public record LoginResponse(String accessToken) {}
```

### UserService.login

```java
@Transactional(readOnly = true)
public LoginResponse login(LoginRequest request) {
  User user = userRepository.findByEmail(request.email())
      .orElseThrow(() -> new BadCredentialsException("이메일 또는 비밀번호가 올바르지 않습니다."));

  if (!passwordEncoder.matches(request.password(), user.getPassword())) {
    throw new BadCredentialsException("이메일 또는 비밀번호가 올바르지 않습니다.");
  }

  String token = jwtProvider.createToken(user.getId());
  return new LoginResponse(token);
}
```

| 코드 | 뜻 |
|---|---|
| `orElseThrow` | 상자가 비었으면(없는 이메일) 예외 |
| `passwordEncoder.matches(입력, DB값)` | 입력값을 같은 방식으로 바꿔서 비교. **DB값을 되돌리는 게 아님** |
| `readOnly = true` | 조회 전용 → DB가 가볍게 처리 |
| `BadCredentialsException` | Spring Security의 "인증 정보 틀림" 예외 |

### 🔐 이메일 없음 / 비밀번호 틀림 → 같은 메시지인 이유

"없는 이메일입니다"라고 알려주면 공격자가 이메일을 하나씩 넣어보며 **누가 가입했는지 알아낼 수 있다** (계정 열거 공격). 그래서 일부러 구분하지 않는다.

### Controller / Security / ExceptionHandler

```java
// UserController
@PostMapping("/login")
public LoginResponse login(@Valid @RequestBody LoginRequest request) {
  return userService.login(request);
}

// SecurityConfig
.requestMatchers("/api/users/login").permitAll()

// GlobalExceptionHandler
@ExceptionHandler(BadCredentialsException.class)
@ResponseStatus(HttpStatus.UNAUTHORIZED)
public Map<String, String> handleBadCredentials(BadCredentialsException e) {
  return Map.of("message", e.getMessage());
}
```

- 로그인은 새로 만드는 게 아니라 `@ResponseStatus` 없음 → 기본 **200**
- 로그인 실패 → **401** (누군지 확인 못 함)

### 결과

| 요청 | 응답 |
|---|---|
| 올바른 이메일/비밀번호 | 200 `{"accessToken":"eyJ..."}` ✔ |
| 비밀번호 틀림 | 401 `{"message":"이메일 또는 비밀번호가..."}` ✔ |
| 없는 이메일 | 401 **같은 메시지** ✔ |

---

## 5. JwtAuthenticationFilter — 입구의 손목밴드 검사

```java
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

  private final JwtProvider jwtProvider;

  @Override
  protected void doFilterInternal(HttpServletRequest request,
                                  HttpServletResponse response,
                                  FilterChain filterChain) throws ServletException, IOException {

    String header = request.getHeader("Authorization");

    if (header != null && header.startsWith("Bearer ")) {
      String token = header.substring(7);
      try {
        Long userId = jwtProvider.getUserId(token);
        var auth = new UsernamePasswordAuthenticationToken(userId, null, List.of());
        SecurityContextHolder.getContext().setAuthentication(auth);
      } catch (JwtException | IllegalArgumentException e) {
        // 가짜/만료 → 기록 안 함 (로그인 안 한 사람으로 취급)
      }
    }

    filterChain.doFilter(request, response);
  }
}
```

| 코드 | 뜻 |
|---|---|
| `OncePerRequestFilter` | 요청 하나당 딱 한 번 실행 |
| `Authorization: Bearer <토큰>` | 토큰 보내는 표준 방식. `"Bearer "`가 7글자 → `substring(7)` |
| `SecurityContextHolder` | 이번 요청 동안의 **방문자 명부** |
| `UsernamePasswordAuthenticationToken(userId, null, List.of())` | 명부에 적는 내용 (누구, 비밀번호 없음, 권한 없음) |
| `filterChain.doFilter` | **다음 단계로 넘기기.** 빠지면 요청이 멈춘다 |

### 필터에서 바로 막지 않는 이유

- 필터의 역할: **"누구인지 확인해서 적어두기"** (인증, Authentication)
- 들어가도 되는지 판단: **SecurityConfig 규칙** (인가, Authorization)
- 역할을 나눠두면 signup/login처럼 열린 주소는 토큰이 이상해도 그대로 통과한다.

### SecurityConfig 변경

```java
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

  private final JwtProvider jwtProvider;

  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http
        // ... (기존 설정)
        .exceptionHandling(e -> e
            .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
        .addFilterBefore(new JwtAuthenticationFilter(jwtProvider),
            UsernamePasswordAuthenticationFilter.class);
    return http.build();
  }
}
```

- `addFilterBefore`: 우리 필터를 Spring 기본 로그인 필터 **앞에** 끼움
- `authenticationEntryPoint(401)`: 로그인 필요한 곳에 토큰 없이 오면 **401** (설정 안 하면 403이라 "권한 없음"과 헷갈림)
- 필터에 `@Component`를 안 붙인 이유: 붙이면 Spring이 **한 번 더 자동 등록**해서 엉뚱한 곳에서도 실행됨

### 401 vs 403

| 코드 | 뜻 | 예시 |
|---|---|---|
| 401 Unauthorized | **누군지 모름** (로그인 안 함 / 토큰 이상) | 토큰 없이 `/me` |
| 403 Forbidden | **누군지 알지만 권한 없음** | 일반 회원이 관리자 API 호출 (나중에) |

---

## 6. 내 정보 API — /me

```java
// MeResponse
public record MeResponse(Long id, String email, String nickname) {
  public static MeResponse from(User user) {
    return new MeResponse(user.getId(), user.getEmail(), user.getNickname());
  }
}

// UserService
@Transactional(readOnly = true)
public MeResponse getMe(Long userId) {
  User user = userRepository.findById(userId)
      .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회원입니다."));
  return MeResponse.from(user);
}

// UserController
@GetMapping("/me")
public MeResponse getMe(@AuthenticationPrincipal Long userId) {
  return userService.getMe(userId);
}
```

- `User`를 그대로 반환하면 **암호화된 비밀번호까지 응답에 나간다** → 응답 DTO로 필요한 칸만.
- `from()`: User → DTO 변환 도우미 (정적 팩토리 메서드)
- `@AuthenticationPrincipal`: 필터가 명부에 적은 "회원 1번"을 꺼내줌

### 🔐 왜 `/api/users/{id}`가 아니라 `/me`인가

주소로 번호를 받으면 남의 번호를 넣어서 **다른 사람 정보를 볼 수 있다**. 토큰에서 꺼낸 번호만 쓰면 **본인 정보만** 볼 수 있다.

### 확인 방법 (PowerShell)

```powershell
# 1) 로그인해서 토큰을 변수에 저장
$token = (Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/users/login -ContentType "application/json" -Body '{"email":"test@test.com","password":"12345678"}').accessToken

# 2) 토큰으로 내 정보 → 200 + id/email/nickname
Invoke-RestMethod -Uri http://localhost:8080/api/users/me -Headers @{ Authorization = "Bearer $token" }

# 3) 토큰 없이 → 401
curl.exe -i http://localhost:8080/api/users/me

# 4) 가짜 토큰 → 401
curl.exe -i http://localhost:8080/api/users/me -H "Authorization: Bearer abc.def.ghi"
```

---

## 7. record vs class

| | `record` | `class` |
|---|---|---|
| 모양 | `record A( 타입 이름, 타입 이름 ) {}` | `class A { 타입 이름; 타입 이름; }` |
| 값 꺼내기 | `a.email()` **자동 생성** | getter 직접 or Lombok `@Getter` |
| 값 변경 | 불가 (불변) | 가능 |
| 용도 | DTO (값 전달) | Entity (상태가 바뀜) |

---

## 8. 🔥 트러블슈팅 기록

### ① Docker: `failed to connect to the docker API at npipe:...`
- **원인**: Docker Desktop이 꺼져 있음 (재부팅 후 자동 실행 안 됨)
- **해결**: Docker Desktop 실행 → "Engine running" 확인 → `docker compose up -d`

### ② yml에 같은 키 두 번 (`application:` 중복)
- **증상**: `compileJava`는 성공, 하지만 서버 시작 시 에러 가능
- **원인**: `compileJava`는 **자바 코드만** 검사. yml은 서버를 켜야 읽는다.
- **교훈**: 설정 파일을 바꾸면 `bootRun`까지 해봐야 확인된다.

### ③ VS Code: `The import io.jsonwebtoken cannot be resolved`
- **원인**: Gradle은 라이브러리를 받았지만 VS Code가 아직 모름
- **해결**: `Ctrl + Shift + P` → `Java: Reload Projects` (안 되면 `Java: Clean Java Language Server Workspace`)
- **교훈**: 진짜 기준은 **Gradle 빌드 결과**. 편집기 빨간 줄 ≠ 컴파일 에러.

### ④ `keys cannot be resolved` / `insert "}" to complete MethodBody`
- `keys` → `Keys` (클래스 이름은 대문자. 자바는 대소문자 구분)
- 메서드를 닫는 `}` 누락, `return` 누락
- **팁**: 메서드 하나 다 치면 `}`까지 닫고 다음으로. `{` 옆에 커서 두면 짝 괄호가 강조됨.

### ⑤ `No tests found for given includes`
- **원인 1**: `JwtProvider.java`(진짜 코드)를 `test` 폴더에 만듦 → `main`으로 이동
- **원인 2**: `JwtProviderTest.java` 파일이 아예 없음 (안 만들었거나 저장 안 함)
- **확인**: 탭 이름 옆 `●` = 저장 안 됨 → `Ctrl + S`

### ⑥ `cannot find symbol: method email()` (location: LoginRequest)
- **원인**: `LoginRequest`를 `record`가 아니라 `class`로 만듦 → `email()` 자동 생성 안 됨
- **에러 읽는 법**: `location: ... of type LoginRequest` → **그 타입의 파일**을 열어봐야 한다.

### ⑦ PowerShell vs cmd

| | cmd | PowerShell |
|---|---|---|
| 프롬프트 | `D:\...>` | `PS D:\...>` |
| Gradle | `gradlew bootRun` | `.\gradlew bootRun` |
| curl | `curl` | `curl.exe` (그냥 `curl`은 다른 명령의 별명) |
| JSON 요청 | curl + `\"` | `Invoke-RestMethod` + `'{"a":"b"}'` |

---

## 9. 자주 쓴 명령어 (PowerShell)

```powershell
docker compose up -d                                          # DB 켜기
.\gradlew compileJava                                         # 컴파일
.\gradlew test --tests "com.mood.api.auth.JwtProviderTest"    # 특정 테스트만
.\gradlew bootRun                                             # 서버 실행 (끄기: Ctrl + C)

# 로그인 → 토큰 저장
$token = (Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/users/login -ContentType "application/json" -Body '{"email":"test@test.com","password":"12345678"}').accessToken
$token                                                        # 토큰 전체 보기

# 토큰으로 요청
Invoke-RestMethod -Uri http://localhost:8080/api/users/me -Headers @{ Authorization = "Bearer $token" }

# 상태 코드까지 보기
curl.exe -i http://localhost:8080/api/users/me
```

- VS Code 자동 import: 빨간 단어에 커서 → `Ctrl + .` → Import

---

## 10. 면접 예상 질문 — 내 말로 답해보기

1. **세션 방식과 JWT 방식의 차이는? 왜 JWT를 골랐나요?**
2. **JWT는 어떻게 생겼고, 각 부분은 무슨 역할인가요?**
3. **JWT는 암호화되어 있나요? 그럼 토큰에 무엇을 넣으면 안 되나요?**
4. **토큰 위조는 어떻게 막나요?** (→ 서명 + 시크릿 키)
5. **시크릿 키는 어디에 보관했나요?**
6. **로그인 실패 시 "이메일 없음"과 "비밀번호 틀림"을 구분하지 않은 이유는?**
7. **401과 403의 차이는?**
8. **필터에서 가짜 토큰을 바로 막지 않고 넘긴 이유는?** (인증 vs 인가)
9. **`/api/users/{id}` 대신 `/me`로 만든 이유는?**
10. **토큰이 탈취되면 어떻게 되나요? 어떻게 대비할 수 있나요?**
    → 만료 전까지는 막을 수 없다. 그래서 유효기간을 짧게(1시간) 둔다. 더 나아가면 **리프레시 토큰**, 토큰 블랙리스트(Redis) 등을 쓴다. *(다음 단계 후보)*

---

## 11. 숙제

- [ ] `createToken(1L)` → `createToken(2L)`로 바꿔 테스트 실행 → 어떤 테스트가 어떤 메시지로 실패하는지 확인 후 되돌리기
- [ ] 토큰을 jwt.io에 붙여넣고 `sub`, `iat`, `exp`가 코드 **어느 줄**에서 들어갔는지 찾기
- [ ] jwt.io에서 `sub`를 `"2"`로 바꾼 토큰으로 `/me` 요청 → 결과와 **이유** 한 문장
- [ ] `.env`를 깃허브에 올리면 생기는 일 한 문장 ("누군가 내 키로 ___를 만들 수 있다")
- [ ] 면접 질문 1, 3, 7번 소리 내서 답해보기

---

## 다음: 2~3일차 — 기록(사진 + 감정) CRUD

- `Record` 엔티티 (User와 연관관계 `@ManyToOne`)
- 하루 1개 제한: `user_id + 날짜` 유니크 (KST 기준)
- 사진 업로드 (MinIO 대체 스토리지 선택)
- 내 기록만 수정/삭제 가능 → 오늘 만든 `@AuthenticationPrincipal` 활용
