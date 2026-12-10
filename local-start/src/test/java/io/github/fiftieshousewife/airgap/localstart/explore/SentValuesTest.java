package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The explorer's log holds each value sent, but a secret's and one the settings give, as a login's
class SentValuesTest {

    @Test
    void withholdsASecretAndAValueTheSettingsGive() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("firstname", "Ada");
        sent.put("apiToken", "t");
        final Behaviour behaviour = Behaviour.builder().values(sent).given(Arrays.asList("username")).build();
        assertThat(SentValues.shown(behaviour)).containsExactly(entry("firstname", "Ada"),
                entry("apiToken", SentValues.WITHHELD), entry("username", SentValues.WITHHELD));
    }
}
