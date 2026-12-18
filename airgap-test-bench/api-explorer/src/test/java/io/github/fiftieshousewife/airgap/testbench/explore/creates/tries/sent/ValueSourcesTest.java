package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.sent;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.FieldSource;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.Fit;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.SentValue;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.ValueSource;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ValueSourcesTest {

    private static Optional<ValueSource> sourceOf(final CreateTries tries, final String field) {
        final Map<String, FieldSource> shown = tries.shown(tries.body());
        return shown.get(field).sent().map(SentValue::getSource);
    }

    @Test
    @DisplayName("The first body's values are a marker, an example and the run's date, each as proposed")
    void givesTheFirstBodysValuesTheirSources() {
        final CreateTries tries = tries(fields());

        assertAll(
                () -> assertThat(sourceOf(tries, "productId")).contains(ValueSource.MARKER),
                () -> assertThat(sourceOf(tries, "locale")).contains(ValueSource.EXAMPLE),
                () -> assertThat(sourceOf(tries, "submittedOnDate")).contains(ValueSource.RUN_DATE),
                () -> assertThat(tries.shown(tries.body()).get("productId").sent().map(SentValue::getFit))
                        .contains(Fit.AS_PROPOSED));
    }

    @Test
    @DisplayName("A fresh marker after a clash is a marker, and a row's key found for a lookup is a row")
    void givesAMovedValueTheSourceOfWhatChoseIt() {
        final CreateTries tries = tries(fields());
        tries.after(TryOutcome.builder().status(403).text("duplicate").clash(tries.body().get("externalId")).build());
        tries.after(LoanCreate.failed(400, "The parameter productId is invalid",
                reference("m_product_loan", tries.body().get("productId"))));

        assertAll(
                () -> assertThat(sourceOf(tries, "externalId")).contains(ValueSource.MARKER),
                () -> assertThat(sourceOf(tries, "productId")).contains(ValueSource.ROW));
    }
}
