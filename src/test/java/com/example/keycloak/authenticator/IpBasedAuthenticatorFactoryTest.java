package com.example.keycloak.authenticator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.keycloak.authentication.Authenticator;
import org.keycloak.models.AuthenticationExecutionModel;
import org.keycloak.provider.ProviderConfigProperty;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for IpBasedAuthenticatorFactory.
 */
@DisplayName("IpBasedAuthenticatorFactory")
class IpBasedAuthenticatorFactoryTest {

    private IpBasedAuthenticatorFactory authenticatorFactory;

    @BeforeEach
    void setUp() {
        authenticatorFactory = new IpBasedAuthenticatorFactory();
    }

    @Test
    @DisplayName("Should return correct provider ID")
    void shouldReturnCorrectProviderId() {
        String id = authenticatorFactory.getId();

        assertThat(id).isEqualTo("ip-based-authenticator");
    }

    @Test
    @DisplayName("Should return correct display type")
    void shouldReturnCorrectDisplayType() {
        String displayType = authenticatorFactory.getDisplayType();

        assertThat(displayType).isEqualTo("IP-Based Access Control");
    }

    @Test
    @DisplayName("Should return correct reference category")
    void shouldReturnCorrectReferenceCategory() {
        String category = authenticatorFactory.getReferenceCategory();

        assertThat(category).isEqualTo("ip-validation");
    }

    @Test
    @DisplayName("Should return helpful help text")
    void shouldReturnHelpfulHelpText() {
        String helpText = authenticatorFactory.getHelpText();

        assertThat(helpText)
                .isNotEmpty()
                .contains("IP address")
                .contains("allowedIPs")
                .contains("CIDR");
    }

    @Test
    @DisplayName("Should not be configurable")
    void shouldNotBeConfigurable() {
        boolean configurable = authenticatorFactory.isConfigurable();

        assertThat(configurable).isFalse();
    }

    @Test
    @DisplayName("Should not allow user setup")
    void shouldNotAllowUserSetup() {
        boolean userSetupAllowed = authenticatorFactory.isUserSetupAllowed();

        assertThat(userSetupAllowed).isFalse();
    }

    @Test
    @DisplayName("Should return empty config properties")
    void shouldReturnEmptyConfigProperties() {
        List<ProviderConfigProperty> configProperties = authenticatorFactory.getConfigProperties();

        assertThat(configProperties).isEmpty();
    }

    @Test
    @DisplayName("Should support REQUIRED, ALTERNATIVE, and DISABLED requirements")
    void shouldSupportRequirements() {
        AuthenticationExecutionModel.Requirement[] requirements = authenticatorFactory.getRequirementChoices();

        assertThat(requirements).containsExactlyInAnyOrder(
                AuthenticationExecutionModel.Requirement.REQUIRED,
                AuthenticationExecutionModel.Requirement.ALTERNATIVE,
                AuthenticationExecutionModel.Requirement.DISABLED
        );
    }

    @Test
    @DisplayName("Should create authenticator instance")
    void shouldCreateAuthenticatorInstance() {
        Authenticator authenticator = authenticatorFactory.create(null);  // Session not needed for creation

        assertThat(authenticator).isNotNull();
        assertThat(authenticator).isInstanceOf(IpBasedAuthenticator.class);
    }

    @Test
    @DisplayName("Should return same authenticator instance (singleton)")
    void shouldReturnSameAuthenticatorInstance() {
        Authenticator authenticator1 = authenticatorFactory.create(null);
        Authenticator authenticator2 = authenticatorFactory.create(null);

        assertThat(authenticator1).isSameAs(authenticator2);
    }

    @Test
    @DisplayName("init should not throw exception")
    void initShouldNotThrowException() {
        // Should not throw
        authenticatorFactory.init(null);
    }

    @Test
    @DisplayName("postInit should not throw exception")
    void postInitShouldNotThrowException() {
        // Should not throw
        authenticatorFactory.postInit(null);
    }

    @Test
    @DisplayName("close should not throw exception")
    void closeShouldNotThrowException() {
        // Should not throw
        authenticatorFactory.close();
    }
}
