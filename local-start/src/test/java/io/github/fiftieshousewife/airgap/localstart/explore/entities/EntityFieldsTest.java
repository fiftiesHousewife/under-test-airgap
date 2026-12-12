package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URISyntaxException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EntityFieldsTest {

    private static Map<String, String> columns(final String entity) throws URISyntaxException {
        final Map<String, String> columns = new LinkedHashMap<>();
        new EntityFields(TestClasses.classes()).each(TestClasses.fixture(entity),
                (column, field) -> columns.put(column, field.name));
        return columns;
    }

    // The column each field is kept in: named, or the field's own name; the embedded object's and the mapped
    // superclass's fields with them; and no static or transient field
    @Test
    void walksTheEntitysFieldsItsEmbeddedObjectsAndItsMappedSuperclass() throws URISyntaxException {
        assertThat(columns("TermLoan")).containsExactly(
                Map.entry("loan_kind", "kind"),
                Map.entry("amortization_type", "amortization"),
                Map.entry("term_frequency", "frequency"),
                Map.entry("repayment", "repayment"),
                Map.entry("note", "note"),
                Map.entry("currency_code", "currency"));
    }

    // A guest extends a member, a table's class; a member's parent is a field of another entity, not an embedded
    // object, so it is a column of its own; and Object, a member's superclass, is no entity
    @Test
    void walksASuperclassThatIsATablesAndKeepsAFieldOfAnotherEntityAsAColumn() throws URISyntaxException {
        assertThat(columns("Guest")).containsOnlyKeys("status_enum", "display_name", "parent");
    }
}
