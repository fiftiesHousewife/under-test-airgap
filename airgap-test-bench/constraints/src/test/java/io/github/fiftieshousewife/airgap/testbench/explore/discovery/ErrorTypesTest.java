package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ErrorTypesTest {

    @Test
    @DisplayName("An exception made with a list of errors gathers them in the list's item type")
    void readsTheItemTypeOfTheListAnExceptionTakes() {
        assertThat(ErrorTypes.of(new ClassFiles(FixtureMethods::classFile),
                FixtureMethods.FIXTURE.replace('/', '.') + "TermsInvalid"))
                .containsExactly(FixtureMethods.FIXTURE + "TermError");
    }
}
