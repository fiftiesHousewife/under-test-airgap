package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SharedTest {

    @Test
    @DisplayName("Two shared terms given equal arguments are equal, though the arguments are separate objects")
    void comparesArgumentsByValue() {
        final Term of = new Operation("+", new Param(1), new Const(2L));
        assertThat(new Shared(of, Collections.singletonMap(1, new Unknown("arg1"))))
                .isEqualTo(new Shared(of, Collections.singletonMap(1, new Unknown("arg1"))));
    }
}
