package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// The columns a statement compares with true or false, or says are NULL, as a shape still shows them; a column said
// not to be NULL, or compared after NOT, is left out, as is a comparison with a ?
class FixedConditionsTest {

    private static List<String> fixed(final String shape) {
        return StatementReader.fixedConditions(shape).stream().map(condition -> condition.getColumn().getQualifier()
                + "." + condition.getColumn().getColumn() + " " + condition.getValue()).collect(Collectors.toList());
    }

    @Test
    void readsColumnsComparedWithTrueOrFalseAndThoseSaidToBeNull() {
        assertThat(fixed("SELECT l.id FROM m_loan l JOIN m_client c ON l.client_id = c.id WHERE l.id = ?"
                + " AND l.is_deleted = false AND c.is_staff = TRUE AND l.closedon_date IS NULL"
                + " AND c.office_id IS NOT NULL AND NOT l.is_npa = true AND l.loan_status_id = ?"))
                .containsExactly("l.is_deleted false", "c.is_staff true", "l.closedon_date null");
    }
}
