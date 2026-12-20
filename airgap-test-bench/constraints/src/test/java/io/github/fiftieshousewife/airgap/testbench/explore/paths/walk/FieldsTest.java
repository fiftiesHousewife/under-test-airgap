package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Embedded;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FieldsTest {

    @Test
    @DisplayName("A field of an object the method made reads as what its constructor stored, though a setter exists")
    void readsAFieldOfAMadeObjectAsItsConstructorStoredIt() {
        assertThat(WalkFixtures.paths(Embedded.class, "<init>", "(Ljava/lang/String;Ljava/lang/String;)V"))
                .extracting(WalkFixtures::described)
                .singleElement()
                .satisfies(p -> assertThat(p).contains("p1 != null", "\"CUMULATIVE\".equals(p2)"));
    }
}
