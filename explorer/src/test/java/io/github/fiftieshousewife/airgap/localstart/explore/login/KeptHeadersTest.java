package io.github.fiftieshousewife.airgap.localstart.explore.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Map;
import org.junit.jupiter.api.Test;

// The headers sent with every request: a login's token kept in place of the one before, and dropped before a login
// again; a header the login or the settings send is theirs
class KeptHeadersTest {

    @Test
    void keepsATokenInPlaceOfTheOneBeforeAndDropsItButNotTheLoginsOrTheSettings() {
        final KeptHeaders headers = new KeptHeaders(Map.of("Authorization", "Basic a"), Map.of("Tenant", "default"));
        final boolean kept = headers.keep("X-Token", "first");
        headers.keep("X-Token", "second");
        final Map<String, String> withToken = Map.copyOf(headers.all());
        headers.keep("X-Token", null);
        assertAll(
                () -> assertThat(kept).isTrue(),
                () -> assertThat(withToken).containsEntry("X-Token", "second"),
                () -> assertThat(headers.keep("Authorization", null)).isFalse(),
                () -> assertThat(headers.all()).containsOnlyKeys("Authorization", "Tenant"));
    }
}
