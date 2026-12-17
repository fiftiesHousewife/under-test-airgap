package io.github.fiftieshousewife.airgap.testbench.explore.replay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CreatesLiveTest {

    @Test
    @DisplayName("Creates are named as a method and a path ending each; none, or a method with no path, is refused")
    void readsEachCreateAsAMethodAndAPath() {
        assertAll(
                () -> assertThat(CreatesLive.routes(Arrays.asList("POST", "/loans", "POST", "/clients")))
                        .containsExactly("POST /loans", "POST /clients"),
                () -> assertThatThrownBy(() -> CreatesLive.routes(Collections.emptyList()))
                        .isInstanceOf(IllegalArgumentException.class),
                () -> assertThatThrownBy(() -> CreatesLive.routes(Arrays.asList("POST", "/loans", "POST")))
                        .isInstanceOf(IllegalArgumentException.class));
    }
}
