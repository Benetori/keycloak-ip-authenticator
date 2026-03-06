# Integration Testing

이 디렉토리에는 Keycloak IP-Based Authenticator의 통합 테스트 환경이 포함되어 있습니다.

## 📋 구성 요소

### Docker Compose 환경

```
docker-compose.yaml
├── postgres       # Keycloak database
├── keycloak       # Keycloak server with IP authenticator
└── nginx          # Reverse proxy for X-Forwarded-For testing
```

### 테스트 데이터

**Realm:** `test`

**Client:**
- Client ID: `test-client`
- Client Secret: `test-secret`

**Test Users:**

| Username | Password | allowedIPs | 설명 |
|----------|----------|------------|------|
| `testuser` | `password123` | `192.168.1.100,10.0.0.0/24` | 특정 IP + CIDR 범위 |
| `adminuser` | `admin123` | `192.168.1.100,192.168.1.101,172.16.0.0/12` | 여러 IP + CIDR |
| `noipuser` | `password123` | (없음) | allowedIPs 속성 없음 |

### Nginx Ports

| Port | X-Forwarded-For | 용도 |
|------|----------------|------|
| `80` | 실제 client IP | 기본 프록시 |
| `8081` | `192.168.1.100` | 허용된 IP 시뮬레이션 |
| `8082` | `1.2.3.4` | 차단된 IP 시뮬레이션 |

## 🚀 빠른 시작

### 1. JAR 빌드

```bash
# 프로젝트 루트에서
mvn clean package
```

### 2. Docker Compose 시작

```bash
# 프로젝트 루트에서
docker-compose up -d
```

### 3. 로그 확인

```bash
# Keycloak 로그
docker-compose logs -f keycloak

# Nginx 로그
docker-compose logs -f nginx

# 모든 로그
docker-compose logs -f
```

### 4. Keycloak 준비 대기

Keycloak이 완전히 시작될 때까지 기다립니다 (약 1-2분):

```bash
# Health check
curl http://localhost:8080/health/ready

# 또는 로그에서 "Started" 메시지 확인
docker-compose logs keycloak | grep "Started"
```

### 5. 통합 테스트 실행

```bash
# 프로젝트 루트에서
./test/scripts/test-integration.sh
```

**예상 출력:**

```
========================================
Keycloak IP Authenticator Integration Tests
========================================

Waiting for Keycloak to be ready...
✓ Keycloak is ready

----------------------------------------
Test: Test 1: Allowed IP - testuser from 192.168.1.100
  User: testuser
  Port: 8081
  Expected: success
✓ PASSED - Login successful (HTTP 200)
  Access token received

----------------------------------------
Test: Test 2: Blocked IP - testuser from 1.2.3.4
  User: testuser
  Port: 8082
  Expected: failure
✓ PASSED - Login denied (HTTP 401)

...

========================================
Test Summary
========================================
Passed: 7
Failed: 0
Total: 7

All tests passed! ✓
```

## 🧪 수동 테스트

### Admin Console 접속

```bash
# URL
http://localhost:8080

# Credentials
Username: admin
Password: admin
```

### 토큰 요청 테스트

**성공 케이스 (허용된 IP):**

```bash
curl -X POST "http://localhost:8081/realms/test/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=test-client" \
  -d "client_secret=test-secret" \
  -d "username=testuser" \
  -d "password=password123"
```

**실패 케이스 (차단된 IP):**

```bash
curl -X POST "http://localhost:8082/realms/test/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=test-client" \
  -d "client_secret=test-secret" \
  -d "username=testuser" \
  -d "password=password123"
```

### Custom X-Forwarded-For 테스트

```bash
# 직접 Keycloak에 특정 IP로 요청
curl -X POST "http://localhost:8080/realms/test/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -H "X-Forwarded-For: 192.168.1.100" \
  -d "grant_type=password" \
  -d "client_id=test-client" \
  -d "client_secret=test-secret" \
  -d "username=testuser" \
  -d "password=password123"
```

**주의:** Keycloak이 직접 노출되면 X-Forwarded-For 스푸핑 가능! 프로덕션에서는 반드시 신뢰할 수 있는 프록시 뒤에 배치해야 합니다.

## 📊 로그 분석

### IP 인증 성공 로그

```bash
docker-compose exec keycloak cat /opt/keycloak/data/log/keycloak.log | grep "IP authentication successful"
```

**예시:**
```
INFO  [com.example.keycloak.authenticator.IpBasedAuthenticator] IP authentication successful for user testuser: client IP 192.168.1.100 matched allowed IPs
```

### IP 인증 실패 로그

```bash
docker-compose exec keycloak cat /opt/keycloak/data/log/keycloak.log | grep "IP authentication failed"
```

**예시:**
```
WARN  [com.example.keycloak.authenticator.IpBasedAuthenticator] IP authentication failed for user testuser: client IP 1.2.3.4 not in allowed IPs 192.168.1.100,10.0.0.0/24
```

### Authenticator 로딩 확인

```bash
docker-compose logs keycloak | grep -i "ip-based-authenticator"
```

**예상 출력:**
```
INFO  [org.keycloak.services] ... Loaded SPI authenticator (provider = ip-based-authenticator)
```

## 🔧 사용자 정의

### 새 사용자 추가

`test/import/test-realm.json` 파일을 수정:

```json
{
  "username": "newuser",
  "enabled": true,
  "credentials": [
    {
      "type": "password",
      "value": "newpassword",
      "temporary": false
    }
  ],
  "attributes": {
    "allowedIPs": ["203.0.113.0/24"]
  }
}
```

재시작:

```bash
docker-compose down -v
docker-compose up -d
```

### Nginx Port 추가

`test/nginx/nginx.conf`에 새 server 블록 추가:

```nginx
server {
    listen 8083;
    server_name localhost;

    location / {
        proxy_pass http://keycloak;
        proxy_set_header X-Forwarded-For 203.0.113.45;  # Custom IP
        proxy_set_header Host $host;
    }
}
```

`docker-compose.yaml`에 포트 추가:

```yaml
nginx:
  ports:
    - "80:80"
    - "8081:8081"
    - "8082:8082"
    - "8083:8083"  # 새 포트
```

재시작:

```bash
docker-compose restart nginx
```

## 🐛 문제 해결

### Authenticator가 로드되지 않음

```bash
# JAR 파일 확인
ls -l target/keycloak-ip-authenticator-1.0.0.jar

# 다시 빌드
mvn clean package

# 컨테이너 재시작
docker-compose restart keycloak

# 로그 확인
docker-compose logs keycloak | grep -i "provider"
```

### Realm import 실패

```bash
# Realm import 로그 확인
docker-compose logs keycloak | grep -i import

# 수동 import
docker-compose exec keycloak /opt/keycloak/bin/kc.sh import \
  --file /opt/keycloak/data/import/test-realm.json
```

### 데이터베이스 초기화

```bash
# 모든 데이터 삭제 및 재시작
docker-compose down -v
docker-compose up -d
```

### 포트 충돌

이미 사용 중인 포트가 있으면 `docker-compose.yaml`에서 변경:

```yaml
keycloak:
  ports:
    - "8090:8080"  # 8080 대신 8090 사용
```

## 📝 테스트 시나리오

### 시나리오 1: 정확한 IP 매칭

```bash
# allowedIPs: 192.168.1.100
curl -X POST "http://localhost:8081/realms/test/protocol/openid-connect/token" \
  -d "grant_type=password" \
  -d "client_id=test-client" \
  -d "client_secret=test-secret" \
  -d "username=testuser" \
  -d "password=password123"
```

✅ 예상: 200 OK, 토큰 반환

### 시나리오 2: CIDR 범위 매칭

```bash
# allowedIPs: 10.0.0.0/24
# X-Forwarded-For를 10.0.0.50으로 설정한 커스텀 요청 필요
```

### 시나리오 3: 다중 IP 매칭

```bash
# allowedIPs: 192.168.1.100,192.168.1.101
# adminuser 테스트
curl -X POST "http://localhost:8081/realms/test/protocol/openid-connect/token" \
  -d "grant_type=password" \
  -d "client_id=test-client" \
  -d "client_secret=test-secret" \
  -d "username=adminuser" \
  -d "password=admin123"
```

✅ 예상: 200 OK

### 시나리오 4: allowedIPs 없는 사용자

```bash
# noipuser - allowedIPs 속성 없음
curl -X POST "http://localhost:8081/realms/test/protocol/openid-connect/token" \
  -d "grant_type=password" \
  -d "client_id=test-client" \
  -d "client_secret=test-secret" \
  -d "username=noipuser" \
  -d "password=password123"
```

❌ 예상: 401 Unauthorized

## 🧹 정리

```bash
# 컨테이너 중지 및 삭제
docker-compose down

# 볼륨도 함께 삭제 (데이터베이스 초기화)
docker-compose down -v

# 이미지도 삭제
docker-compose down --rmi all -v
```

## 📚 추가 리소스

- [Keycloak Documentation](https://www.keycloak.org/documentation)
- [Nginx Proxy Configuration](https://docs.nginx.com/nginx/admin-guide/web-server/reverse-proxy/)
- [Docker Compose Reference](https://docs.docker.com/compose/)
