# Keycloak IP-Based Access Control - Design Document

**Date:** 2026-03-06
**Status:** Design Approved
**Approach:** Custom Keycloak Authenticator SPI

---

## 1. Overview

This document outlines the design for implementing IP-based access control in Keycloak. The feature allows administrators to restrict user logins based on allowed IP addresses or CIDR ranges stored in user attributes.

### 1.1 Requirements Summary

- **IP Storage**: User attribute `allowedIPs` stores comma-separated IPs and CIDR ranges (e.g., `192.168.1.100,10.0.0.0/24`)
- **IP Source**: Extract client IP from `X-Forwarded-For` header (leftmost IP)
- **Matching Logic**: Support both exact IP matching and CIDR range matching
- **Access Policy**: Deny access if client IP doesn't match any allowed IP/range
- **Logging**: Log all authentication attempts (success and failure) for audit

---

## 2. Architecture

### 2.1 Component Overview

```
┌─────────────────┐
│   User Login    │
└────────┬────────┘
         │
         ▼
┌─────────────────────────────────────┐
│  Keycloak Authentication Flow       │
│  ┌───────────────────────────────┐  │
│  │  Username/Password Check      │  │
│  └──────────┬────────────────────┘  │
│             ▼                        │
│  ┌───────────────────────────────┐  │
│  │  IP-Based Authenticator (NEW) │  │
│  │  • Read allowedIPs attribute  │  │
│  │  • Extract X-Forwarded-For IP │  │
│  │  • Match IP/CIDR              │  │
│  │  • Log result                 │  │
│  └──────────┬────────────────────┘  │
│             ▼                        │
│  ┌───────────────────────────────┐  │
│  │  Success/Failure              │  │
│  └───────────────────────────────┘  │
└─────────────────────────────────────┘
```

### 2.2 Technology Stack

- **Language**: Java 11+
- **Build Tool**: Maven
- **Keycloak SPI**: Authenticator SPI
- **Dependencies**:
  - Keycloak Server SPI (`org.keycloak:keycloak-server-spi`)
  - Keycloak Services (`org.keycloak:keycloak-services`)
  - Apache Commons IP Math (`com.github.seancfoley:ipaddress`) for CIDR matching

---

## 3. Detailed Design

### 3.1 Project Structure

```
keycloak-ip-authenticator/
├── pom.xml
├── src/
│   └── main/
│       ├── java/
│       │   └── com/
│       │       └── example/
│       │           └── keycloak/
│       │               ├── IpBasedAuthenticator.java
│       │               ├── IpBasedAuthenticatorFactory.java
│       │               └── util/
│       │                   └── IpMatcher.java
│       └── resources/
│           └── META-INF/
│               └── services/
│                   └── org.keycloak.authentication.AuthenticatorFactory
└── README.md
```

### 3.2 Core Components

#### 3.2.1 IpBasedAuthenticatorFactory

Implements `AuthenticatorFactory` interface:
- **ID**: `ip-based-authenticator`
- **Display Name**: "IP-Based Access Control"
- **Provider ID**: Unique identifier for the authenticator
- **Configuration**: None required (uses user attributes)

#### 3.2.2 IpBasedAuthenticator

Implements `Authenticator` interface:

**Key Methods:**
- `authenticate(AuthenticationFlowContext context)`: Main authentication logic
- `action(AuthenticationFlowContext context)`: Not used (no user interaction)
- `requiresUser()`: Returns `true` (needs user context)
- `configuredFor()`: Returns `true` (always enabled)

**Authentication Flow:**
1. Get authenticated user from context
2. Read `allowedIPs` attribute from user
3. Extract client IP from `X-Forwarded-For` header
4. Parse allowed IPs (split by comma)
5. Check if client IP matches any allowed IP/CIDR
6. Log result
7. Return success or failure

#### 3.2.3 IpMatcher Utility

Helper class for IP matching logic:

**Methods:**
- `isIpAllowed(String clientIp, String allowedIpsString)`: Main matching method
- `matchesIpOrCidr(String clientIp, String allowedEntry)`: Check single IP/CIDR
- `parseIpAddress(String ip)`: Convert string IP to InetAddress
- `isInCidrRange(String ip, String cidr)`: CIDR range checking

**CIDR Matching Logic:**
- Use Apache Commons IP library (`IPAddress`, `IPAddressString`)
- Parse CIDR notation (e.g., `10.0.0.0/24`)
- Check if client IP falls within range

### 3.3 IP Extraction Logic

**X-Forwarded-For Header Format:**
```
X-Forwarded-For: client-ip, proxy1-ip, proxy2-ip
```

**Extraction Strategy:**
```java
String xForwardedFor = context.getHttpRequest()
    .getHttpHeaders()
    .getHeaderString("X-Forwarded-For");

String clientIp;
if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
    // Get leftmost IP (original client)
    clientIp = xForwardedFor.split(",")[0].trim();
} else {
    // Fallback to direct connection IP
    clientIp = context.getConnection().getRemoteAddr();
}
```

### 3.4 User Attribute Format

**Attribute Name:** `allowedIPs`

**Format:** Comma-separated list of IPs and CIDR ranges

**Examples:**
- Single IP: `192.168.1.100`
- Multiple IPs: `192.168.1.100,10.0.0.50`
- CIDR range: `10.0.0.0/24`
- Mixed: `192.168.1.100,10.0.0.0/24,172.16.0.0/16`

**Validation:** No validation in authenticator (fail-safe: invalid entries are skipped)

### 3.5 Logging

**Log Events:**
1. **Success**: `INFO` level
   ```
   IP authentication successful for user [username]: client IP [ip] matched allowed IPs [allowedIps]
   ```

2. **Failure**: `WARN` level
   ```
   IP authentication failed for user [username]: client IP [ip] not in allowed IPs [allowedIps]
   ```

3. **Missing Attribute**: `INFO` level
   ```
   No allowedIPs attribute found for user [username], denying access
   ```

4. **Missing X-Forwarded-For**: `DEBUG` level
   ```
   X-Forwarded-For header not found, using connection IP [ip]
   ```

**Logger:**
```java
private static final Logger logger = Logger.getLogger(IpBasedAuthenticator.class);
```

---

## 4. Implementation Details

### 4.1 Maven Dependencies

```xml
<dependencies>
    <!-- Keycloak SPI -->
    <dependency>
        <groupId>org.keycloak</groupId>
        <artifactId>keycloak-server-spi</artifactId>
        <version>${keycloak.version}</version>
        <scope>provided</scope>
    </dependency>

    <dependency>
        <groupId>org.keycloak</groupId>
        <artifactId>keycloak-server-spi-private</artifactId>
        <version>${keycloak.version}</version>
        <scope>provided</scope>
    </dependency>

    <dependency>
        <groupId>org.keycloak</groupId>
        <artifactId>keycloak-services</artifactId>
        <version>${keycloak.version}</version>
        <scope>provided</scope>
    </dependency>

    <!-- IP Address library for CIDR matching -->
    <dependency>
        <groupId>com.github.seancfoley</groupId>
        <artifactId>ipaddress</artifactId>
        <version>5.4.0</version>
    </dependency>
</dependencies>
```

### 4.2 Service Provider Registration

Create file: `src/main/resources/META-INF/services/org.keycloak.authentication.AuthenticatorFactory`

Content:
```
com.example.keycloak.IpBasedAuthenticatorFactory
```

### 4.3 Error Handling

**Scenarios:**
1. **No allowedIPs attribute**: Deny access, log info
2. **Empty allowedIPs**: Deny access, log info
3. **Invalid IP format in attribute**: Skip entry, continue checking others
4. **Invalid CIDR format**: Skip entry, continue checking others
5. **No X-Forwarded-For header**: Use direct connection IP, log debug
6. **Null/empty client IP**: Deny access, log error

---

## 5. Deployment

### 5.1 Build Process

```bash
mvn clean package
```

Output: `target/keycloak-ip-authenticator-1.0.0.jar`

### 5.2 Deployment Steps

1. **Copy JAR to Keycloak:**
   ```bash
   cp target/keycloak-ip-authenticator-1.0.0.jar \
      /opt/keycloak/providers/
   ```

2. **Restart Keycloak:**
   ```bash
   # Standalone mode
   /opt/keycloak/bin/kc.sh start

   # Or reload (if hot reload enabled)
   /opt/keycloak/bin/kc.sh build
   ```

3. **Configure Authentication Flow:**
   - Login to Keycloak Admin Console
   - Navigate to: **Authentication** → **Flows**
   - Duplicate "Browser Flow" (e.g., "Browser with IP Check")
   - Add execution: **IP-Based Access Control**
   - Set requirement: **REQUIRED**
   - Bind flow to clients or realm

4. **Configure User Attributes:**
   - Navigate to: **Users** → Select user → **Attributes**
   - Add attribute:
     - Key: `allowedIPs`
     - Value: `192.168.1.100,10.0.0.0/24` (example)
   - Save

### 5.3 Authentication Flow Example

```
Browser with IP Check (ALTERNATIVE)
├── Cookie (ALTERNATIVE)
├── Kerberos (DISABLED)
└── Forms (ALTERNATIVE)
    ├── Username Password Form (REQUIRED)
    ├── IP-Based Access Control (REQUIRED) ← NEW
    └── OTP Form (CONDITIONAL)
```

---

## 6. Testing & Verification

### 6.1 Unit Testing

**Test Cases:**
1. Exact IP match - should allow
2. IP not in list - should deny
3. IP in CIDR range - should allow
4. IP outside CIDR range - should deny
5. Multiple IPs, one matches - should allow
6. Multiple IPs, none match - should deny
7. Empty allowedIPs attribute - should deny
8. No allowedIPs attribute - should deny
9. Invalid IP format in attribute - should skip and continue
10. X-Forwarded-For with multiple IPs - should use leftmost

### 6.2 Integration Testing

**Manual Test Steps:**

1. **Setup:**
   - Deploy authenticator to Keycloak
   - Create test realm
   - Create test user with `allowedIPs: 127.0.0.1,192.168.1.0/24`
   - Configure authentication flow with IP authenticator

2. **Test from allowed IP:**
   ```bash
   curl -X POST http://keycloak:8080/realms/test/protocol/openid-connect/token \
     -H "X-Forwarded-For: 192.168.1.100" \
     -d "grant_type=password" \
     -d "client_id=test-client" \
     -d "username=testuser" \
     -d "password=password"
   ```
   **Expected:** Success (200 OK, access token returned)

3. **Test from blocked IP:**
   ```bash
   curl -X POST http://keycloak:8080/realms/test/protocol/openid-connect/token \
     -H "X-Forwarded-For: 1.2.3.4" \
     -d "grant_type=password" \
     -d "client_id=test-client" \
     -d "username=testuser" \
     -d "password=password"
   ```
   **Expected:** Failure (401 Unauthorized)

4. **Check logs:**
   ```bash
   tail -f /opt/keycloak/data/log/keycloak.log | grep "IP authentication"
   ```
   **Expected:** Log entries showing IP check results

### 6.3 End-to-End Testing

**Scenario:** User login via browser

1. **Setup reverse proxy** (Nginx) to add X-Forwarded-For:
   ```nginx
   location /auth {
       proxy_pass http://keycloak:8080;
       proxy_set_header X-Forwarded-For $remote_addr;
   }
   ```

2. **Test login:**
   - Open browser
   - Navigate to Keycloak application
   - Enter credentials
   - Verify:
     - From allowed IP: Login succeeds
     - From blocked IP: Login fails with error message

3. **Verify audit logs:**
   - Check Keycloak admin console: Events
   - Look for login events with IP information

---

## 7. Configuration Management

### 7.1 Environment-Specific Configuration

**Development:**
- Allow broad IP ranges for testing
- Enable detailed logging (DEBUG level)

**Production:**
- Restrict to specific IPs/ranges
- Standard logging (INFO/WARN level)
- Monitor authentication failures

### 7.2 User Management

**Adding Allowed IPs:**
- Via Admin Console: Users → Attributes
- Via REST API:
  ```bash
  curl -X PUT http://keycloak:8080/admin/realms/myrealm/users/{userId} \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '{
      "attributes": {
        "allowedIPs": ["192.168.1.100,10.0.0.0/24"]
      }
    }'
  ```

**Bulk Import:**
- Use Keycloak's user import feature with attribute mappings
- CSV format: `username,email,allowedIPs`

---

## 8. Security Considerations

### 8.1 X-Forwarded-For Spoofing

**Risk:** If Keycloak is directly exposed to the internet (no trusted proxy), attackers can spoof X-Forwarded-For header.

**Mitigation:**
- Always deploy Keycloak behind a trusted reverse proxy
- Configure proxy to strip client-provided X-Forwarded-For and set its own
- Consider adding configuration option to trust/ignore X-Forwarded-For

### 8.2 IP Attribute Management

**Risk:** Unauthorized modification of `allowedIPs` attribute

**Mitigation:**
- Restrict who can modify user attributes (admin roles only)
- Enable audit logging for attribute changes
- Consider attribute-level permissions if available

### 8.3 Logging Sensitive Data

**Risk:** IP addresses may be considered PII in some jurisdictions

**Mitigation:**
- Document that IP addresses are logged
- Ensure log retention policies comply with regulations
- Consider anonymizing IPs in logs if required

---

## 9. Future Enhancements (Out of Scope)

1. **Configurable IP header name**: Allow checking other headers (X-Real-IP, CF-Connecting-IP)
2. **IP history tracking**: Store login IPs for anomaly detection
3. **Dynamic IP whitelist**: Integration with external IP reputation services
4. **MFA fallback**: Require MFA when IP doesn't match (instead of deny)
5. **Geolocation-based restrictions**: Allow/deny based on country
6. **Rate limiting**: Limit login attempts from unknown IPs
7. **Admin UI**: Custom UI for managing allowed IPs (instead of attributes tab)

---

## 10. References

- [Keycloak Authentication SPI Documentation](https://www.keycloak.org/docs/latest/server_development/#_auth_spi)
- [Keycloak Server Development Guide](https://www.keycloak.org/docs/latest/server_development/)
- [Apache Commons IP Address Library](https://github.com/seancfoley/IPAddress)
- [X-Forwarded-For Header Specification](https://developer.mozilla.org/en-US/docs/Web/HTTP/Headers/X-Forwarded-For)

---

## 11. Appendix

### 11.1 Sample Code Structure

**IpBasedAuthenticator.java** (skeleton):
```java
public class IpBasedAuthenticator implements Authenticator {

    private static final Logger logger = Logger.getLogger(IpBasedAuthenticator.class);
    private static final String ALLOWED_IPS_ATTRIBUTE = "allowedIPs";

    @Override
    public void authenticate(AuthenticationFlowContext context) {
        // 1. Get user
        UserModel user = context.getUser();

        // 2. Get allowed IPs from user attribute
        String allowedIpsStr = user.getFirstAttribute(ALLOWED_IPS_ATTRIBUTE);

        // 3. Extract client IP from X-Forwarded-For
        String clientIp = extractClientIp(context);

        // 4. Check if IP is allowed
        if (IpMatcher.isIpAllowed(clientIp, allowedIpsStr)) {
            logger.infof("IP authentication successful for user %s: client IP %s matched",
                user.getUsername(), clientIp);
            context.success();
        } else {
            logger.warnf("IP authentication failed for user %s: client IP %s not in allowed IPs %s",
                user.getUsername(), clientIp, allowedIpsStr);
            context.failure(AuthenticationFlowError.INVALID_CREDENTIALS);
        }
    }

    private String extractClientIp(AuthenticationFlowContext context) {
        String xForwardedFor = context.getHttpRequest()
            .getHttpHeaders()
            .getHeaderString("X-Forwarded-For");

        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }

        return context.getConnection().getRemoteAddr();
    }

    // ... other required methods
}
```

### 11.2 CIDR Matching Example

```java
public class IpMatcher {

    public static boolean isIpAllowed(String clientIp, String allowedIpsStr) {
        if (allowedIpsStr == null || allowedIpsStr.trim().isEmpty()) {
            return false;
        }

        String[] allowedEntries = allowedIpsStr.split(",");
        for (String entry : allowedEntries) {
            entry = entry.trim();
            if (matchesIpOrCidr(clientIp, entry)) {
                return true;
            }
        }

        return false;
    }

    private static boolean matchesIpOrCidr(String clientIp, String allowedEntry) {
        try {
            if (allowedEntry.contains("/")) {
                // CIDR notation
                IPAddressString ipStr = new IPAddressString(clientIp);
                IPAddressString cidrStr = new IPAddressString(allowedEntry);

                IPAddress clientAddr = ipStr.toAddress();
                IPAddress cidrAddr = cidrStr.toAddress();

                return cidrAddr.contains(clientAddr);
            } else {
                // Exact IP match
                return clientIp.equals(allowedEntry);
            }
        } catch (Exception e) {
            // Invalid format, skip this entry
            return false;
        }
    }
}
```

---

## Change Log

| Date | Version | Changes |
|------|---------|---------|
| 2026-03-06 | 1.0 | Initial design document |

---

**Document Owner:** Development Team
**Last Updated:** 2026-03-06
