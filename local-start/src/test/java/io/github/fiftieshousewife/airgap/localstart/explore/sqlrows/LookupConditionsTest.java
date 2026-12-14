package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Map;
import org.junit.jupiter.api.Test;

// A product looked up by its id with its type in a list of one, as an application reading one kind of product does,
// and with its type not in one
class LookupConditionsTest {

    private static final String MARKER = "1000005";

    private static Map<String, String> own(final String sql) {
        return LookupConditions.of(sql, Map.of(1, MARKER, 2, "2"), MARKER).orElseThrow(IllegalStateException::new)
                .getOwn();
    }

    @Test
    void holdsAColumnInAListAsAConditionAndAColumnNotInOneAsNone() {
        assertAll(
                () -> assertThat(own("SELECT * FROM m_product WHERE id = ? AND product_type IN (?)"))
                        .containsEntry("product_type", "2"),
                () -> assertThat(own("SELECT * FROM m_product WHERE id = ? AND product_type NOT IN (?)"))
                        .doesNotContainKey("product_type"));
    }
}
