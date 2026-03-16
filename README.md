# OpenTelemetry (OTel) Data Redaction & Bytecode Instrumentation Lab 🛡️

이 프로젝트는 오픈텔레메트리(OpenTelemetry) 같은 **APM 도구와 에이전트들이 내부적으로 어떻게 동작하는지** 동료 개발자들에게 직관적으로 설명하기 위해 만들어진 실습(Demo) 저장소입니다.

단순히 "에이전트를 붙였더니 데이터가 수집되더라"를 넘어, 밑단에서 **어떻게 애플리케이션 코드를 전혀 수정하지 않고도** 로깅이 남기도 전에 데이터를 낚아채서 OTel로 보내고, 또 민감한 데이터(전화번호 등)를 안전하게 마스킹(Redaction)하는지 직접 체험해볼 수 있습니다.

---

## 🎯 프로젝트를 만든 이유

애플리케이션(Spring Boot)이 `PreparedStatement.setString()` 등을 호출하여 DB에 쿼리를 날릴 때, OTel 에이전트는 JVM에 로드되는 클래스의 바이트코드를 런타임에 조작(Intercept)합니다. 코드가 실행되기도 전에 밑단에서 데이터를 가로채서:
1. 트레이스(Trace) 스팬을 생성하고
2. 우리가 설정한 정규식 룰에 맞춰 민감 데이터를 마스킹 처리한 뒤
3. 백그라운드에서 OTel Collector로 쏴주는 과정을 **자동화**해 둔 거대한 프로그램일 뿐입니다.

이 레포지토리에서는 이 원리를 증명하기 위해 **[실습 A] 실제 OTel 인프라 풀세트**와, 그 원리를 가장 작게 축소해 직접 구현해 본 **[실습 B] 우리가 직접 만든 미니 에이전트(ByteBuddy)** 두 가지를 모두 제공합니다.

---

## 🏗️ 아키텍처 및 설정

프로젝트는 **Gradle Multi-Module**로 구성되어 있습니다.
- `api-server`: 테스트용 더미 API를 제공하는 Spring Boot 애플리케이션 모듈 (`/api/customers`)
- `simple-jdbc-agent`: ByteBuddy를 이용해 직접 만든 미니 (커스텀) 에이전트 모듈
- `otel/`: OTel Collector, Grafana Tempo 설정 및 OTel 공식 Java Agent 파일 포함

---

## 🛠️ 사전 준비 (Prerequisites)

- **Java 21**
- **Docker & Docker Compose**

---

## 🚀 빠른 시작 가이드 (Quick Start)

### 1단계: 프로젝트 전체 빌드하기
저장소를 클론한 후, Spring Boot 애플리케이션과 커스텀 에이전트를 모두 빌드합니다.
```bash
# Mac/Linux
./gradlew clean build shadowJar

# Windows
gradlew.bat clean build shadowJar
```

### 2단계: Docker Compose로 인프라 실행하기
빌드가 정상적으로 끝났다면, OTel 인프라(Collector, Tempo, Grafana) 및 스프링 서버를 실행합니다.
```bash
docker-compose up -d
```
> 도커 이미지 다운로드 및 컨테이너 구동에 약간의 시간이 소요될 수 있습니다. `docker-compose ps` 명령어로 4개의 컨테이너 상태가 `Up`인지 확인하세요.

---

## 🧪 실습하기

### [실습 A] 실제 OTel 에이전트와 Redaction 경험하기
이 실습은 OTel 공식 에이전트가 쿼리를 가로채고, OTel Collector가 `redaction` 프로세서를 통해 데이터를 마스킹하여 Grafana(Tempo)로 전달하는 실무 환경입니다.

**1. API 호출로 민감 데이터 발생시키기**
쿼리 파라미터로 **검색할 전화번호(민감정보)**와 **이름(일반정보)**을 함께 전송합니다.
```bash
curl -v "http://localhost:8080/api/customers?phone=010-1234-5678&name=Alice"
```

**2. Grafana에서 트레이스 확인하기**
1. 브라우저에서 [http://localhost:3000](http://localhost:3000)으로 접속합니다. (초기 로그인 필요 없음)
2. 좌측 메뉴에서 **Connections -> Data Sources**로 이동한 뒤, **Tempo** 탭(URL: `http://tempo:3200`)이 정상 등록되어 있는지 확인합니다.
3. 좌측 돋보기 메뉴(**Explore**)를 클릭하고 데이터 소스를 **Tempo**로 선택합니다.
4. **Search 탭**에서 `Service Name`을 `my-spring-app`으로 설정하고 `Run query`를 누릅니다.
5. `SELECT customer0_.id...` DB 쿼리 스팬(Span)을 열고 **`db.statement.parameters`** 태그를 확인합니다.
> **기대 결과:** `["010-****-****", "Alice"]` 처럼 전화번호는 가려지고 이름은 그대로 남아야 성공입니다! (마스킹 룰은 `otel/otel-collector-config.yaml`에 있습니다.)


### [실습 B] "마법 해제!" 내가 직접 만든 커스텀 에이전트 구동하기
공식 OTel 에이전트가 내부적으로 어떤 짓을 하는지 증명하기 위해, 직접 작성한 `simple-jdbc-agent`를 적용해 봅니다. 이 에이전트는 `PreparedStatement.setString()` 직전에 바이트코드를 조작해 파라미터를 강제로 치환합니다.

**1. `docker-compose.yaml` 에이전트 교체**
`api-server` 서비스의 `environment` 변수 중 `JAVA_TOOL_OPTIONS`를 찾아 아래와 같이 수정합니다. (현재는 커스텀 에이전트로 설정되어 있습니다.)
```yaml
      # --- [동시 사용 참고] -------------------------------------
      # 두 에이전트를 동시에 쓸 수도 있지만, 같은 바이트코드(PreparedStatement)를 두고 
      # 서로 조작을 다투게 되어 충돌(순서/이중마스킹)이 발생할 수 있습니다. 
      # 실습 시에는 아래 두 개 중 어느 하나만 주석을 해제하여 사용하세요.
      # -------------------------------------------------------------
      
      # --- [실습 A] 실제 OTel 공식 에이전트 (현재 주석 처리) ---
      # - JAVA_TOOL_OPTIONS=-javaagent:/otel-agent.jar
      
      # --- [실습 B] 우리가 만든 커스텀 에이전트 (현재 활성화) ---
      - JAVA_TOOL_OPTIONS=-javaagent:/custom-agent.jar
```

**2. 컨테이너 재시작 및 API 호출**
```bash
docker-compose up -d --force-recreate api-server

# 잠시 후 서버가 켜지면 API 다시 호출
curl -v "http://localhost:8080/api/customers?phone=010-4321-8765&name=Charlie"
```

**3. 도커 로그에서 "가로채기" 입증하기**
```bash
docker-compose logs api-server
```
컨테이너 로그를 보시면, 애플리케이션의 컨트롤러나 레포지토리에 단 한 줄의 로깅 코드도 넣지 않았음에도 아래와 같이 **JDBC 쿼리 직전에 값이 가로채어져 변조되는 것**을 목격할 수 있습니다!
```text
[SimpleJdbcAgent] 🕵️‍♂️ 에이전트가 로드되었습니다! JDBC 쿼리 감시를 시작합니다.
[SimpleJdbcAgent] 🚨 민감 정보 감지! 원본 데이터: 010-4321-8765
[SimpleJdbcAgent] 🛡️ 마스킹 완료: 010-****-**** (Agent Mod)
```

---

## 🧹 실습 종료하기 (Tear Down)
실습이 끝난 후 컨테이너들을 종료하고 생성된 파일(볼륨 등)을 지우려면 아래 명령어를 실행하세요.
```bash
docker-compose down
```
