package io.github.fiftieshousewife.airgap.agentapi.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class SecretNamesTest {

    @Test
    void namesPasswordsTokensKeysAndAColumnNamedPassButNotWordsThatHoldPass() {
        assertThat(Arrays.asList("USERS.PASSWORD", "update wp_users set user_pass = ?", "pass", "api_key",
                "ACCESS_TOKEN", "salt", "client_secret", "passenger", "compass", "bypassed", "name", null).stream()
                .filter(SecretNames::named).collect(Collectors.toList()))
                .containsExactly("USERS.PASSWORD", "update wp_users set user_pass = ?", "pass", "api_key",
                        "ACCESS_TOKEN", "salt", "client_secret");
    }
}
