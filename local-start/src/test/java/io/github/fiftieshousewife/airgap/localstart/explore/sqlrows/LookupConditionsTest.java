package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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
    void holdsAQuotedColumnInAListWhoseRecordedShapeHasOnePlaceholderForTwoValues() {
        assertThat(LookupConditions.of("SELECT \"id\", \"name\" FROM \"m_product\" WHERE((\"id\" = ?) AND"
                + "(\"product_type\" IN(?)))", Map.of(1, MARKER, 2, "200", 3, "300"), MARKER)
                .map(RowConditions::getOwn)).hasValueSatisfying(own -> assertThat(own)
                .containsEntry("product_type", "200"));
    }

    @Test
    void holdsTheTypeOfAProductReadByAnOrmByItsIdAndAListOfTypes() throws IOException {
        final String sql;
        try (InputStream in = LookupConditionsTest.class.getResourceAsStream("product-by-id-and-type.sql")) {
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(LookupConditions.of(sql, Map.of(1, MARKER, 2, "200", 3, "300"), MARKER)
                .map(RowConditions::getOwn)).hasValueSatisfying(own -> assertThat(own)
                .containsEntry("deposit_type_enum", "200"));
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
