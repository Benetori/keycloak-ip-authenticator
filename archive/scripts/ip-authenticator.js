/**
 * Keycloak IP-Based Access Control Authenticator (JavaScript)
 *
 * This script authenticator checks if the user's IP address (from X-Forwarded-For header)
 * matches any of the allowed IPs or CIDR ranges stored in the user's "allowedIPs" attribute.
 *
 * User Attribute Format:
 * - Key: allowedIPs
 * - Value: Comma-separated IPs and CIDR ranges (e.g., "192.168.1.100,10.0.0.0/24")
 *
 * Requirements:
 * - Keycloak 17 or below (Script Authenticator removed in Keycloak 18+)
 */

// Import Java classes for IP handling and logging
var AuthenticationFlowError = Java.type("org.keycloak.authentication.AuthenticationFlowError");
var InetAddress = Java.type("java.net.InetAddress");
var Logger = Java.type("org.jboss.logging.Logger");

var logger = Logger.getLogger("com.example.keycloak.IpAuthenticator");

// Configuration
var ALLOWED_IPS_ATTRIBUTE = "allowedIPs";
var XFF_HEADER = "X-Forwarded-For";

/**
 * Main authentication function called by Keycloak
 */
function authenticate(context) {
    var user = context.getUser();
    var username = user.getUsername();

    logger.debugf("Starting IP authentication for user: %s", username);

    // 1. Get allowed IPs from user attribute
    var allowedIpsStr = user.getFirstAttribute(ALLOWED_IPS_ATTRIBUTE);

    if (!allowedIpsStr || allowedIpsStr.trim().length === 0) {
        logger.warnf("No allowedIPs attribute found for user %s, denying access", username);
        context.failure(AuthenticationFlowError.INVALID_CREDENTIALS);
        return;
    }

    // 2. Extract client IP from X-Forwarded-For header
    var clientIp = extractClientIp(context);

    if (!clientIp) {
        logger.errorf("Unable to extract client IP for user %s, denying access", username);
        context.failure(AuthenticationFlowError.INVALID_CREDENTIALS);
        return;
    }

    logger.debugf("Client IP: %s, Allowed IPs: %s", clientIp, allowedIpsStr);

    // 3. Check if client IP matches any allowed IP/CIDR
    if (isIpAllowed(clientIp, allowedIpsStr)) {
        logger.infof("IP authentication successful for user %s: client IP %s matched allowed IPs",
                     username, clientIp);
        context.success();
    } else {
        logger.warnf("IP authentication failed for user %s: client IP %s not in allowed IPs %s",
                     username, clientIp, allowedIpsStr);
        context.failure(AuthenticationFlowError.INVALID_CREDENTIALS);
    }
}

/**
 * Extract client IP from X-Forwarded-For header (leftmost IP)
 * Falls back to direct connection IP if header is not present
 */
function extractClientIp(context) {
    try {
        var httpRequest = context.getHttpRequest();
        var headers = httpRequest.getHttpHeaders();
        var xForwardedFor = headers.getHeaderString(XFF_HEADER);

        if (xForwardedFor && xForwardedFor.trim().length > 0) {
            // X-Forwarded-For format: "client, proxy1, proxy2"
            // Get leftmost IP (original client)
            var ips = xForwardedFor.split(",");
            var clientIp = ips[0].trim();
            logger.debugf("Extracted IP from X-Forwarded-For: %s", clientIp);
            return clientIp;
        } else {
            // Fallback to direct connection IP
            var remoteAddr = context.getConnection().getRemoteAddr();
            logger.debugf("X-Forwarded-For not found, using connection IP: %s", remoteAddr);
            return remoteAddr;
        }
    } catch (e) {
        logger.errorf("Error extracting client IP: %s", e.message);
        return null;
    }
}

/**
 * Check if client IP matches any allowed IP or CIDR range
 */
function isIpAllowed(clientIp, allowedIpsStr) {
    var allowedEntries = allowedIpsStr.split(",");

    for (var i = 0; i < allowedEntries.length; i++) {
        var entry = allowedEntries[i].trim();

        if (entry.length === 0) {
            continue;
        }

        try {
            if (entry.indexOf("/") !== -1) {
                // CIDR notation (e.g., "10.0.0.0/24")
                if (matchesCidr(clientIp, entry)) {
                    logger.debugf("Client IP %s matches CIDR %s", clientIp, entry);
                    return true;
                }
            } else {
                // Exact IP match
                if (clientIp === entry) {
                    logger.debugf("Client IP %s matches exact IP %s", clientIp, entry);
                    return true;
                }
            }
        } catch (e) {
            logger.warnf("Invalid IP/CIDR format '%s', skipping: %s", entry, e.message);
            // Continue checking other entries
        }
    }

    return false;
}

/**
 * Check if an IP address is within a CIDR range
 * Uses Java's InetAddress for IP manipulation
 */
function matchesCidr(ipStr, cidrStr) {
    try {
        // Parse CIDR notation (e.g., "10.0.0.0/24")
        var parts = cidrStr.split("/");
        var networkIp = parts[0].trim();
        var prefixLength = parseInt(parts[1].trim());

        // Convert IP strings to byte arrays
        var clientAddr = InetAddress.getByName(ipStr);
        var networkAddr = InetAddress.getByName(networkIp);

        var clientBytes = clientAddr.getAddress();
        var networkBytes = networkAddr.getAddress();

        // Check if same IP version (IPv4 vs IPv6)
        if (clientBytes.length !== networkBytes.length) {
            return false;
        }

        // Calculate network mask
        var fullBytes = Math.floor(prefixLength / 8);
        var remainingBits = prefixLength % 8;

        // Compare full bytes
        for (var i = 0; i < fullBytes; i++) {
            if (clientBytes[i] !== networkBytes[i]) {
                return false;
            }
        }

        // Compare remaining bits if any
        if (remainingBits > 0 && fullBytes < clientBytes.length) {
            var mask = (0xFF << (8 - remainingBits)) & 0xFF;
            var clientMasked = (clientBytes[fullBytes] & 0xFF) & mask;
            var networkMasked = (networkBytes[fullBytes] & 0xFF) & mask;

            if (clientMasked !== networkMasked) {
                return false;
            }
        }

        return true;
    } catch (e) {
        logger.warnf("Error matching CIDR %s: %s", cidrStr, e.message);
        return false;
    }
}

/**
 * Required method: called for user-initiated actions
 * Not used in this authenticator
 */
function action(context) {
    // Not used - this authenticator doesn't require user interaction
}

/**
 * Required method: check if authenticator requires user
 * Returns true because we need user context for attributes
 */
function requiresUser() {
    return true;
}

/**
 * Required method: check if authenticator is configured for user
 * Returns true because authenticator works based on user attributes
 */
function configuredFor(session, realm, user) {
    return true;
}

/**
 * Required method: set required actions
 * Not used in this authenticator
 */
function setRequiredActions(session, realm, user) {
    // No required actions needed
}
