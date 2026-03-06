package com.example.keycloak.util;

import inet.ipaddr.IPAddress;
import inet.ipaddr.IPAddressString;
import org.jboss.logging.Logger;

/**
 * Utility class for IP address matching.
 * Supports both exact IP matching and CIDR range matching.
 */
public class IpMatcher {

    private static final Logger logger = Logger.getLogger(IpMatcher.class);

    /**
     * Check if a client IP is allowed based on a comma-separated list of allowed IPs/CIDR ranges.
     *
     * @param clientIp       The client IP address to check
     * @param allowedIpsStr  Comma-separated list of allowed IPs and CIDR ranges
     *                       Example: "192.168.1.100,10.0.0.0/24,172.16.0.0/12"
     * @return true if the client IP matches any allowed IP or CIDR range, false otherwise
     */
    public static boolean isIpAllowed(String clientIp, String allowedIpsStr) {
        if (allowedIpsStr == null || allowedIpsStr.trim().isEmpty()) {
            logger.debugf("No allowed IPs specified");
            return false;
        }

        if (clientIp == null || clientIp.trim().isEmpty()) {
            logger.debugf("No client IP specified");
            return false;
        }

        String[] allowedEntries = allowedIpsStr.split(",");

        for (String entry : allowedEntries) {
            entry = entry.trim();

            if (entry.isEmpty()) {
                continue;
            }

            try {
                if (matchesIpOrCidr(clientIp, entry)) {
                    logger.debugf("Client IP %s matches entry %s", clientIp, entry);
                    return true;
                }
            } catch (Exception e) {
                logger.warnf("Invalid IP/CIDR format '%s', skipping: %s", entry, e.getMessage());
            }
        }

        logger.debugf("Client IP %s does not match any allowed IPs: %s", clientIp, allowedIpsStr);
        return false;
    }

    /**
     * Check if a client IP matches a single IP address or CIDR range.
     *
     * @param clientIp  The client IP address
     * @param entry     Single IP address or CIDR range (e.g., "192.168.1.100" or "10.0.0.0/24")
     * @return true if the client IP matches, false otherwise
     */
    private static boolean matchesIpOrCidr(String clientIp, String entry) {
        try {
            IPAddressString clientAddrStr = new IPAddressString(clientIp);
            IPAddressString entryAddrStr = new IPAddressString(entry);

            // Validate both addresses
            if (!clientAddrStr.isValid()) {
                logger.warnf("Invalid client IP address: %s", clientIp);
                return false;
            }

            if (!entryAddrStr.isValid()) {
                logger.warnf("Invalid IP/CIDR entry: %s", entry);
                return false;
            }

            IPAddress clientAddr = clientAddrStr.toAddress();
            IPAddress entryAddr = entryAddrStr.toAddress();

            if (entry.contains("/")) {
                // CIDR notation - check if client IP is within the range
                return entryAddr.contains(clientAddr);
            } else {
                // Exact IP match
                return clientAddr.equals(entryAddr);
            }
        } catch (Exception e) {
            logger.warnf("Error matching IP %s with entry %s: %s", clientIp, entry, e.getMessage());
            return false;
        }
    }
}
