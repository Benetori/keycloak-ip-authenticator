# 빠른 테스트 가이드

## 🚀 1분 안에 테스트하기

```bash
# 1. 빌드
mvn clean package

# 2. 시작
docker-compose up -d

# 3. 대기 (1-2분)
docker-compose logs -f keycloak
# "Started" 메시지가 보이면 Ctrl+C

# 4. 테스트 실행
./test/scripts/test-integration.sh
```

## ✅ 예상 결과

```
All tests passed! ✓
Passed: 7
Failed: 0
```

## 📊 테스트 케이스

| # | 테스트 | 결과 |
|---|--------|------|
| 1 | testuser @ 192.168.1.100 (허용) | ✅ 성공 |
| 2 | testuser @ 1.2.3.4 (차단) | ✅ 거부 |
| 3 | adminuser @ 192.168.1.100 (허용) | ✅ 성공 |
| 4 | adminuser @ 1.2.3.4 (차단) | ✅ 거부 |
| 5 | noipuser @ 192.168.1.100 (속성없음) | ✅ 거부 |
| 6 | noipuser @ 1.2.3.4 (속성없음) | ✅ 거부 |
| 7 | 잘못된 비밀번호 | ✅ 거부 |

## 🔍 수동 테스트

### 성공 케이스

```bash
curl -X POST "http://localhost:8081/realms/test/protocol/openid-connect/token" \
  -d "grant_type=password" \
  -d "client_id=test-client" \
  -d "client_secret=test-secret" \
  -d "username=testuser" \
  -d "password=password123"
```

### 실패 케이스

```bash
curl -X POST "http://localhost:8082/realms/test/protocol/openid-connect/token" \
  -d "grant_type=password" \
  -d "client_id=test-client" \
  -d "client_secret=test-secret" \
  -d "username=testuser" \
  -d "password=password123"
```

## 📝 로그 확인

```bash
# IP 인증 성공 로그
docker-compose logs keycloak | grep "IP authentication successful"

# IP 인증 실패 로그
docker-compose logs keycloak | grep "IP authentication failed"

# Authenticator 로딩 확인
docker-compose logs keycloak | grep "ip-based-authenticator"
```

## 🧹 정리

```bash
# 중지
docker-compose down

# 완전 삭제 (데이터 포함)
docker-compose down -v
```

## 🌐 Admin Console

```
URL: http://localhost:8080
Username: admin
Password: admin
```

**Realm:** test
**Authentication Flow:** browser-with-ip

## 📚 상세 문서

- [통합 테스트 상세 가이드](test/README.md)
- [프로젝트 README](README.md)
- [설계 문서](docs/plans/2026-03-06-keycloak-ip-access-control-design.md)
