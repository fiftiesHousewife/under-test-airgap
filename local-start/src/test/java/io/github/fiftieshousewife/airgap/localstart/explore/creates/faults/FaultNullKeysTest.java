package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A NullPointerException whose message is a name alone, as Objects.requireNonNull(locale, "locale") throws it, names
// the value that was null
class FaultNullKeysTest {

    private static final FaultNullKeys KEYS = new FaultNullKeys(Collections.emptyList());

    @Test
    void namesTheValueANullPointerExceptionsMessageIsTheNameOf() {
        assertAll(
                () -> assertThat(KEYS.apply(new Fault("locale", "java.lang.NullPointerException", null)))
                        .containsExactly(Map.entry("locale", "string")),
                () -> assertThat(KEYS.apply(new Fault("Cannot invoke \"String.trim()\" because \"x\" is null",
                        "java.lang.NullPointerException", null))).isEmpty(),
                () -> assertThat(KEYS.apply(new Fault("locale", "java.lang.IllegalStateException", null))).isEmpty());
    }
}
