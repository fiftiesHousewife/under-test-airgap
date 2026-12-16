package io.github.fiftieshousewife.airgap.testbench.explore.entities;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.net.URISyntaxException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EntityFieldsTest {

    private static final String OWN_FIXTURES = "io/github/fiftieshousewife/airgap/testbench/explore/entities/fixture/";

    private static Map<String, String> columns(final String entity) throws URISyntaxException {
        final Map<String, String> columns = new LinkedHashMap<>();
        new EntityFields(TestClasses.classes()).each(TestClasses.fixture(entity),
                (column, field) -> columns.put(column, field.name));
        return columns;
    }

    private static Map<String, String> ownFixtureColumns(final String entity) throws URISyntaxException {
        final ClassFiles classes = TestClasses.classes();
        final Map<String, String> columns = new LinkedHashMap<>();
        new EntityFields(classes).each(classes.named(OWN_FIXTURES + entity).orElseThrow(IllegalStateException::new),
                (column, field) -> columns.put(column, field.name));
        return columns;
    }

    // The column each field is kept in: named, or the field's own name; the embedded object's and the mapped
    // superclass's fields with them; and no static or transient field
    @Test
    void readsTheEntitysFieldsItsEmbeddedObjectsAndItsMappedSuperclass() throws URISyntaxException {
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
    void readsASuperclassThatIsATablesAndKeepsAFieldOfAnotherEntityAsAColumn() throws URISyntaxException {
        assertThat(columns("Guest")).containsOnlyKeys("status_enum", "display_name", "parent");
    }

    // A customer's address is an embeddable object by its class's mark alone, and holds a previous address, read
    // once; the class a customer extends isn't mapped, so its field is kept in no column of the customer's table
    @Test
    void readsAnEmbeddableObjectByItsClassOnceAndLeavesOutAnUnmappedSuperclass() throws URISyntaxException {
        assertThat(ownFixtureColumns("Customer")).containsExactly(
                Map.entry("street", "street"),
                Map.entry("full_name", "name"));
    }
}
