package com.example.keycloak.authenticator;

import org.keycloak.Config;
import org.keycloak.authentication.Authenticator;
import org.keycloak.authentication.AuthenticatorFactory;
import org.keycloak.models.AuthenticationExecutionModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderConfigProperty;

import java.util.Collections;
import java.util.List;

/**
 * Factory for the IP-Based Authenticator.
 * Registers the authenticator with Keycloak and provides metadata.
 */
public class IpBasedAuthenticatorFactory implements AuthenticatorFactory {

    public static final String PROVIDER_ID = "ip-based-authenticator";
    private static final IpBasedAuthenticator SINGLETON = new IpBasedAuthenticator();

    @Override
    public String getDisplayType() {
        return "IP-Based Access Control";
    }

    @Override
    public String getReferenceCategory() {
        return "ip-validation";
    }

    @Override
    public boolean isConfigurable() {
        // No configuration needed at the authenticator level
        // Configuration is done via user attributes
        return false;
    }

    @Override
    public AuthenticationExecutionModel.Requirement[] getRequirementChoices() {
        return new AuthenticationExecutionModel.Requirement[]{
                AuthenticationExecutionModel.Requirement.REQUIRED,
                AuthenticationExecutionModel.Requirement.ALTERNATIVE,
                AuthenticationExecutionModel.Requirement.DISABLED
        };
    }

    @Override
    public boolean isUserSetupAllowed() {
        return false;
    }

    @Override
    public String getHelpText() {
        return "Validates user IP address against allowed IPs/CIDR ranges stored in user attributes. " +
                "User attribute 'allowedIPs' should contain comma-separated IPs and CIDR ranges. " +
                "Example: 192.168.1.100,10.0.0.0/24";
    }

    @Override
    public List<ProviderConfigProperty> getConfigProperties() {
        // No configuration properties needed
        return Collections.emptyList();
    }

    @Override
    public Authenticator create(KeycloakSession session) {
        return SINGLETON;
    }

    @Override
    public void init(Config.Scope config) {
        // No initialization needed
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // No post-initialization needed
    }

    @Override
    public void close() {
        // No resources to close
    }

    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
