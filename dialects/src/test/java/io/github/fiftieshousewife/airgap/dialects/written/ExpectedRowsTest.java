package io.github.fiftieshousewife.airgap.dialects.written;

import static io.github.fiftieshousewife.airgap.dialects.written.Row.deleted;
import static io.github.fiftieshousewife.airgap.dialects.written.Row.inserted;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

// The rows a test expects in a table of rates, compared with those a request changed
class ExpectedRowsTest {

    private final ExpectedRows aNewRate = ExpectedRows.inTable("tenant/rates")
            .expecting(inserted().with("name", "new"));

    @Test
    void agreeWithARowChangedThatHoldsEachColumnTheyName() {
        assertThat(aNewRate.differencesFrom(Arrays.asList(inserted().with("id", "5").with("name", "new"))))
                .isEmpty();
    }

    @Test
    void sayWhichRowWasExpectedAndWhichRowsWereNot() {
        assertThat(aNewRate.differencesFrom(Arrays.asList(inserted().with("name", "other"),
                deleted().with("name", "gone")))).containsExactly(
                        "tenant/rates: expected a row inserted with name = new",
                        "tenant/rates: unexpected row inserted with name = other",
                        "tenant/rates: unexpected row deleted with name = gone");
    }
}
