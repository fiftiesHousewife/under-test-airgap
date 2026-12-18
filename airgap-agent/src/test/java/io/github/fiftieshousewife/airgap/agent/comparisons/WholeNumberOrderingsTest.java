package io.github.fiftieshousewife.airgap.agent.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WholeNumberOrderingsTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("Keeps two whole numbers ordered as intOrder, as a check that an id is above zero orders them")
    void keepsAnOrderingOfTwoWholeNumbersApartFromAnEquality() throws IOException, ReflectiveOperationException {
        final String kept = String.join("\n", ProductCalls.comparisonsOf(folder, (product, made) ->
                product.getMethod("counted", int.class).invoke(made, 6_268_439)));

        assertThat(kept).contains("\"kind\":\"intOrder\"", "\"values\":[\"6268439\",\"1\"]");
    }
}
