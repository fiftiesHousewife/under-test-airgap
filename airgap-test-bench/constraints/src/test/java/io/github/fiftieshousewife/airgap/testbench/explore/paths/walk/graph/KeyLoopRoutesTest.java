package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.CollectedUnsupported;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class KeyLoopRoutesTest {

    private static final MethodRef CREATE = new MethodRef(Type.getInternalName(CollectedUnsupported.class), "create",
            "(Ljava/lang/String;)V");

    @Test
    @DisplayName("The route to a throw after a loop over the body's keys goes round the loop, past its check on a key")
    void goesRoundALoopOverTheBodysKeys() {
        assertThat(GraphFixtures.routeTo(CREATE, "java/lang/IllegalArgumentException")
                .map(r -> r.getGates()
                        .stream()
                        .map(Passed::getInHandler)
                        .map(String::valueOf)
                        .collect(Collectors.joining("; "))))
                .hasValueSatisfying(gates -> assertThat(gates).contains("contains(eachKey(body))"));
    }
}
