package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ThrownTypesTest {

    @Test
    @DisplayName("A method that throws may throw each type it creates: the errors it gathers and the exception")
    void readsEachTypeAMethodThatThrowsCreates() throws IOException {
        assertThat(ThrownTypes.createdWhereThrown(FixtureMethods.method("BuiltValidator", "validate")))
                .contains(FixtureMethods.FIXTURE + "TermErrors", FixtureMethods.FIXTURE + "TermsInvalid");
    }

    @Test
    @DisplayName("A method that holds no throw throws no type it creates")
    void readsNoneInAMethodThatDoesNotThrow() throws IOException {
        assertThat(ThrownTypes.createdWhereThrown(FixtureMethods.method("TermErrors", "parameter"))).isEmpty();
    }
}
