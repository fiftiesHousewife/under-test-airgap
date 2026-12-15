package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.URISyntaxException;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class EnumColumnsTest {

    // The table's and column's names in the case the database gives them, which may differ from the annotations'
    @Test
    void givesTheValueEachEnumColumnOfAnEntitysTableNeeds() throws URISyntaxException {
        final EnumColumns columns = new EnumColumns(TestClasses.folder());

        assertAll(
                () -> assertThat(columns.valueFor("m_term_loan", "amortization_type")).contains("EQUAL_INSTALLMENTS"),
                () -> assertThat(columns.valueFor("M_TERM_LOAN", "CURRENCY_CODE")).contains("GBP"),
                () -> assertThat(columns.valueFor("m_term_loan", "loan_kind")).contains("0"),
                () -> assertThat(columns.valueFor("m_term_loan", "note")).isEmpty(),
                () -> assertThat(columns.valueFor("m_member", "status_enum")).isEmpty(),
                () -> assertThat(columns.valueFor("m_other", "amortization_type")).isEmpty());
    }

    @Test
    void givesNothingOnAClassPathWithNoEntities() {
        assertThat(new EnumColumns(Collections.emptyList()).valueFor("m_term_loan", "loan_kind")).isEmpty();
    }
}
