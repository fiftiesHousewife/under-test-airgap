package io.github.fiftieshousewife.airgap.localstart.explore.struck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// A value struck off for a field isn't sent it again, unless every value is struck, until a create makes a row with
// that id, as a GET for a collateral before any is made gets a 404 for the id the create then makes
class StruckValuesTest {

    private static final String FIELD = "GET /clients/{clientId}/collaterals/{id} id";

    @Test
    void sendsAStruckIdAgainOnceACreateMadeIt() {
        final StruckValues struck = new StruckValues();
        struck.strike(FIELD, "1");
        final List<String> before = struck.valid(FIELD, Arrays.asList("1", "4"));
        final List<String> allStruck = struck.valid(FIELD, Arrays.asList("1"));
        struck.rowMade("1");
        assertAll(
                () -> assertThat(before).containsExactly("4"),
                () -> assertThat(allStruck).containsExactly("1"),
                () -> assertThat(struck.valid(FIELD, Arrays.asList("1", "4"))).containsExactly("1", "4"));
    }
}
