package com.example.keycloak.authenticator;

import com.example.keycloak.util.IpMatcher;
import org.jboss.logging.Logger;
import org.keycloak.authentication.AuthenticationFlowContext;
import org.keycloak.authentication.AuthenticationFlowError;
import org.keycloak.authentication.Authenticator;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;

/**
 * Keycloak Authenticator that validates user IP addresses against allowed IPs/CIDR ranges.
 *
 * The allowed IPs are stored in the user's "allowedIPs" attribute as a comma-separated list.
 * The client IP is extracted from the X-Forwarded-For header (leftmost IP).
 *
 * Example user attribute:
 * - Key: allowedIPs
 * - Value: 192.168.1.100,10.0.0.0/24,172.16.0.0/12
 */
public class IpBasedAuthenticator implements Authenticator {

    private static final Logger logger = Logger.getLogger(IpBasedAuthenticator.class);
    private static final String ALLOWED_IPS_ATTRIBUTE = "allowedIPs";
    private static final String X_FORWARDED_FOR_HEADER = "X-Forwarded-For";

    @Override
    public void authenticate(AuthenticationFlowContext context) {
        UserModel user = context.getUser();

        if (user == null) {
            logger.error("User is null in authentication context");
            context.failure(AuthenticationFlowError.INVALID_USER);
            return;
        }

        String username = user.getUsername();
        logger.debugf("Starting IP authentication for user: %s", username);

        // 1. Get allowed IPs from user attribute
        String allowedIpsStr = user.getFirstAttribute(ALLOWED_IPS_ATTRIBUTE);

        if (allowedIpsStr == null || allowedIpsStr.trim().isEmpty()) {
            logger.warnf("No allowedIPs attribute found for user %s, denying access", username);
            context.failure(AuthenticationFlowError.INVALID_CREDENTIALS);
            return;
        }

        // 2. Extract client IP from X-Forwarded-For header
        String clientIp = extractClientIp(context);

        if (clientIp == null || clientIp.trim().isEmpty()) {
            logger.errorf("Unable to extract client IP for user %s, denying access", username);
            context.failure(AuthenticationFlowError.INVALID_CREDENTIALS);
            return;
        }

        logger.debugf("User: %s, Client IP: %s, Allowed IPs: %s", username, clientIp, allowedIpsStr);

        // 3. Check if client IP matches any allowed IP/CIDR
        if (IpMatcher.isIpAllowed(clientIp, allowedIpsStr)) {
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
     * Extract client IP address from X-Forwarded-For header (leftmost IP).
     * Falls back to direct connection remote address if header is not present.
     *
     * @param context Authentication flow context
     * @return Client IP address, or null if unable to extract
     */
    private String extractClientIp(AuthenticationFlowContext context) {
        try {
            String xForwardedFor = context.getHttpRequest()
                    .getHttpHeaders()
                    .getHeaderString(X_FORWARDED_FOR_HEADER);

            if (xForwardedFor != null && !xForwardedFor.trim().isEmpty()) {
                // X-Forwarded-For format: "client-ip, proxy1-ip, proxy2-ip"
                // Get leftmost IP (original client)
                String[] ips = xForwardedFor.split(",");
                String clientIp = ips[0].trim();
                logger.debugf("Extracted IP from X-Forwarded-For: %s", clientIp);
                return clientIp;
            } else {
                // Fallback to direct connection IP
                String remoteAddr = context.getConnection().getRemoteAddr();
                logger.debugf("X-Forwarded-For not found, using connection IP: %s", remoteAddr);
                return remoteAddr;
            }
        } catch (Exception e) {
            logger.errorf(e, "Error extracting client IP");
            return null;
        }
    }

    @Override
    public void action(AuthenticationFlowContext context) {
        // No user-initiated actions required for this authenticator
    }

    @Override
    public boolean requiresUser() {
        // This authenticator requires a user context to read attributes
        return true;
    }

    @Override
    public boolean configuredFor(KeycloakSession session, RealmModel realm, UserModel user) {
        // This authenticator is always configured (works based on user attributes)
        return true;
    }

    @Override
    public void setRequiredActions(KeycloakSession session, RealmModel realm, UserModel user) {
        // No required actions needed
    }

    @Override
    public void close() {
        // No resources to close
    }
}
