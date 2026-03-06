package com.example.keycloak.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for IpMatcher utility class.
 */
@DisplayName("IpMatcher")
class IpMatcherTest {

    @Nested
    @DisplayName("Exact IP Matching")
    class ExactIpMatching {

        @Test
        @DisplayName("Should match exact single IP")
        void shouldMatchExactSingleIp() {
            String clientIp = "192.168.1.100";
            String allowedIps = "192.168.1.100";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should not match different IP")
        void shouldNotMatchDifferentIp() {
            String clientIp = "192.168.1.100";
            String allowedIps = "192.168.1.101";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("Should match one IP from multiple IPs")
        void shouldMatchOneIpFromMultiple() {
            String clientIp = "192.168.1.100";
            String allowedIps = "10.0.0.1,192.168.1.100,172.16.0.1";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should match with spaces in comma-separated list")
        void shouldMatchWithSpaces() {
            String clientIp = "192.168.1.100";
            String allowedIps = "10.0.0.1, 192.168.1.100, 172.16.0.1";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }
    }

    @Nested
    @DisplayName("CIDR Range Matching")
    class CidrRangeMatching {

        @ParameterizedTest
        @DisplayName("Should match IP in CIDR range /24")
        @CsvSource({
            "10.0.0.0, 10.0.0.0/24",
            "10.0.0.1, 10.0.0.0/24",
            "10.0.0.100, 10.0.0.0/24",
            "10.0.0.255, 10.0.0.0/24"
        })
        void shouldMatchIpInCidrRange24(String clientIp, String allowedIps) {
            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @ParameterizedTest
        @DisplayName("Should not match IP outside CIDR range /24")
        @CsvSource({
            "10.0.1.0, 10.0.0.0/24",
            "10.0.0.0, 10.0.1.0/24",
            "192.168.1.1, 10.0.0.0/24"
        })
        void shouldNotMatchIpOutsideCidrRange24(String clientIp, String allowedIps) {
            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isFalse();
        }

        @ParameterizedTest
        @DisplayName("Should match IP in CIDR range /16")
        @CsvSource({
            "172.16.0.0, 172.16.0.0/12",
            "172.16.100.50, 172.16.0.0/12",
            "172.31.255.255, 172.16.0.0/12"
        })
        void shouldMatchIpInCidrRange16(String clientIp, String allowedIps) {
            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should match IP in CIDR range /8")
        void shouldMatchIpInCidrRange8() {
            String clientIp = "10.123.45.67";
            String allowedIps = "10.0.0.0/8";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should match single IP with /32 CIDR")
        void shouldMatchSingleIpWithCidr32() {
            String clientIp = "192.168.1.100";
            String allowedIps = "192.168.1.100/32";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }
    }

    @Nested
    @DisplayName("Mixed IP and CIDR Matching")
    class MixedIpAndCidrMatching {

        @Test
        @DisplayName("Should match exact IP in mixed list")
        void shouldMatchExactIpInMixedList() {
            String clientIp = "192.168.1.100";
            String allowedIps = "10.0.0.0/8,192.168.1.100,172.16.0.0/12";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should match CIDR range in mixed list")
        void shouldMatchCidrInMixedList() {
            String clientIp = "10.5.10.20";
            String allowedIps = "192.168.1.100,10.0.0.0/8,172.16.0.0/12";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should not match when IP not in mixed list")
        void shouldNotMatchWhenIpNotInMixedList() {
            String clientIp = "203.0.113.45";
            String allowedIps = "192.168.1.100,10.0.0.0/8,172.16.0.0/12";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isFalse();
        }
    }

    @Nested
    @DisplayName("IPv6 Support")
    class Ipv6Support {

        @Test
        @DisplayName("Should match exact IPv6 address")
        void shouldMatchExactIpv6() {
            String clientIp = "2001:db8::1";
            String allowedIps = "2001:db8::1";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should match IPv6 in CIDR range")
        void shouldMatchIpv6InCidr() {
            String clientIp = "2001:db8::100";
            String allowedIps = "2001:db8::/32";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should not match IPv6 outside CIDR range")
        void shouldNotMatchIpv6OutsideCidr() {
            String clientIp = "2001:db9::1";
            String allowedIps = "2001:db8::/32";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isFalse();
        }
    }

    @Nested
    @DisplayName("Edge Cases and Error Handling")
    class EdgeCasesAndErrorHandling {

        @Test
        @DisplayName("Should return false for null client IP")
        void shouldReturnFalseForNullClientIp() {
            String clientIp = null;
            String allowedIps = "192.168.1.100";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("Should return false for empty client IP")
        void shouldReturnFalseForEmptyClientIp() {
            String clientIp = "";
            String allowedIps = "192.168.1.100";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("Should return false for null allowed IPs")
        void shouldReturnFalseForNullAllowedIps() {
            String clientIp = "192.168.1.100";
            String allowedIps = null;

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("Should return false for empty allowed IPs")
        void shouldReturnFalseForEmptyAllowedIps() {
            String clientIp = "192.168.1.100";
            String allowedIps = "";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("Should skip invalid IP format in list")
        void shouldSkipInvalidIpFormatInList() {
            String clientIp = "192.168.1.100";
            String allowedIps = "invalid-ip,192.168.1.100,also-invalid";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should skip invalid CIDR format in list")
        void shouldSkipInvalidCidrFormatInList() {
            String clientIp = "192.168.1.100";
            String allowedIps = "10.0.0.0/invalid,192.168.1.100,10.0.0.0/999";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should handle whitespace-only allowed IPs")
        void shouldHandleWhitespaceOnlyAllowedIps() {
            String clientIp = "192.168.1.100";
            String allowedIps = "   ";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("Should handle empty entries in comma-separated list")
        void shouldHandleEmptyEntriesInList() {
            String clientIp = "192.168.1.100";
            String allowedIps = ",,192.168.1.100,,";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @ParameterizedTest
        @DisplayName("Should return false for invalid client IP format")
        @ValueSource(strings = {"invalid", "999.999.999.999", "192.168.1", "192.168.1.256"})
        void shouldReturnFalseForInvalidClientIpFormat(String clientIp) {
            String allowedIps = "192.168.1.100";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isFalse();
        }
    }

    @Nested
    @DisplayName("Real-World Scenarios")
    class RealWorldScenarios {

        @Test
        @DisplayName("Corporate network: match user from office subnet")
        void corporateNetworkOfficeSubnet() {
            String clientIp = "192.168.10.42";
            String allowedIps = "192.168.10.0/24";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("VPN scenario: match specific VPN IPs")
        void vpnScenarioSpecificIps() {
            String clientIp = "10.8.0.15";
            String allowedIps = "10.8.0.0/24,192.168.1.100";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Multi-location: match user from any office")
        void multiLocationAnyOffice() {
            String clientIp = "172.16.5.100";
            String allowedIps = "10.0.0.0/8,172.16.0.0/12,192.168.0.0/16";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Remote worker: match home and office IPs")
        void remoteWorkerHomeAndOffice() {
            String clientIp = "203.0.113.45";
            String allowedIps = "203.0.113.45,192.168.1.0/24";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Public internet: block unauthorized IP")
        void publicInternetBlockUnauthorized() {
            String clientIp = "1.2.3.4";
            String allowedIps = "192.168.1.0/24,10.0.0.0/8";

            boolean result = IpMatcher.isIpAllowed(clientIp, allowedIps);

            assertThat(result).isFalse();
        }
    }
}
