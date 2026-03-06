#!/bin/bash

# Integration Test Script for Keycloak IP-Based Authenticator
# This script tests various scenarios with different IP addresses

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Configuration
KEYCLOAK_URL="http://localhost"
REALM="test"
CLIENT_ID="test-client"
CLIENT_SECRET="test-secret"

# Test counters
PASSED=0
FAILED=0

echo "========================================"
echo "Keycloak IP Authenticator Integration Tests"
echo "========================================"
echo ""

# Wait for Keycloak to be ready
echo "Waiting for Keycloak to be ready..."
for i in {1..30}; do
    if curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/health/ready | grep -q "200"; then
        echo -e "${GREEN}✓ Keycloak is ready${NC}"
        break
    fi
    echo "Waiting... ($i/30)"
    sleep 2
done

sleep 5  # Additional wait for authenticator to be loaded

echo ""

# Helper function to test login
test_login() {
    local test_name="$1"
    local username="$2"
    local password="$3"
    local port="$4"  # Nginx port (80=real IP, 8081=simulated allowed IP, 8082=simulated blocked IP)
    local expected_result="$5"  # "success" or "failure"

    echo "----------------------------------------"
    echo "Test: $test_name"
    echo "  User: $username"
    echo "  Port: $port"
    echo "  Expected: $expected_result"

    response=$(curl -s -w "\n%{http_code}" -X POST \
        "${KEYCLOAK_URL}:${port}/realms/${REALM}/protocol/openid-connect/token" \
        -H "Content-Type: application/x-www-form-urlencoded" \
        -d "grant_type=password" \
        -d "client_id=${CLIENT_ID}" \
        -d "client_secret=${CLIENT_SECRET}" \
        -d "username=${username}" \
        -d "password=${password}")

    http_code=$(echo "$response" | tail -n1)
    body=$(echo "$response" | sed '$d')

    if [ "$expected_result" == "success" ]; then
        if [ "$http_code" == "200" ]; then
            echo -e "${GREEN}✓ PASSED${NC} - Login successful (HTTP $http_code)"
            echo "  Access token received"
            PASSED=$((PASSED + 1))
        else
            echo -e "${RED}✗ FAILED${NC} - Expected success but got HTTP $http_code"
            echo "  Response: $body"
            FAILED=$((FAILED + 1))
        fi
    else
        if [ "$http_code" != "200" ]; then
            echo -e "${GREEN}✓ PASSED${NC} - Login denied (HTTP $http_code)"
            PASSED=$((PASSED + 1))
        else
            echo -e "${RED}✗ FAILED${NC} - Expected failure but got HTTP $http_code"
            echo "  Response: $body"
            FAILED=$((FAILED + 1))
        fi
    fi
    echo ""
}

# Test 1: Allowed IP (192.168.1.100) - Should succeed
test_login "Test 1: Allowed IP - testuser from 192.168.1.100" \
    "testuser" "password123" "8081" "success"

# Test 2: Blocked IP (1.2.3.4) - Should fail
test_login "Test 2: Blocked IP - testuser from 1.2.3.4" \
    "testuser" "password123" "8082" "failure"

# Test 3: Admin user with allowed IP - Should succeed
test_login "Test 3: Admin allowed IP - adminuser from 192.168.1.100" \
    "adminuser" "admin123" "8081" "success"

# Test 4: Admin user with blocked IP - Should fail
test_login "Test 4: Admin blocked IP - adminuser from 1.2.3.4" \
    "adminuser" "admin123" "8082" "failure"

# Test 5: User with no allowedIPs attribute - Should fail
test_login "Test 5: No allowedIPs attribute - noipuser from 192.168.1.100" \
    "noipuser" "password123" "8081" "failure"

# Test 6: User with no allowedIPs attribute from blocked IP - Should fail
test_login "Test 6: No allowedIPs attribute - noipuser from 1.2.3.4" \
    "noipuser" "password123" "8082" "failure"

# Test 7: Wrong password (even from allowed IP) - Should fail
test_login "Test 7: Wrong password - testuser with wrong password from allowed IP" \
    "testuser" "wrongpassword" "8081" "failure"

echo "========================================"
echo "Test Summary"
echo "========================================"
echo -e "${GREEN}Passed: $PASSED${NC}"
echo -e "${RED}Failed: $FAILED${NC}"
echo "Total: $((PASSED + FAILED))"
echo ""

if [ $FAILED -eq 0 ]; then
    echo -e "${GREEN}All tests passed! ✓${NC}"
    exit 0
else
    echo -e "${RED}Some tests failed! ✗${NC}"
    exit 1
fi
