package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ParentRowsTest {

    private static final String CHARGES = "POST /loans/{loanId}/charges";

    @Test
    void givesAPathFieldTheNewestRowOfTheTableItsParentMadeARowIn() {
        final ParentRows parents = new ParentRows((table, ignoredField) -> "m_loan".equals(table) ? Optional.of("7")
                : Optional.empty());
        final boolean readyBefore = parents.isReady(CHARGES);
        parents.keep(Collections.singletonMap("POST /loans", Next.made("m_loan")));
        assertAll(
                () -> assertThat(readyBefore).isFalse(),
                () -> assertThat(parents.of(CHARGES)).containsExactly(entry("loanId", "7")),
                () -> assertThat(parents.isReady(CHARGES)).isTrue(),
                () -> assertThat(parents.tableOf("POST /loans")).contains("m_loan"),
                () -> assertThat(parents.isReady("POST /clients/{clientId}/notes")).isFalse());
    }

    @Test
    void keepsNoTableForACreateThatMadeNoRow() {
        final ParentRows parents = new ParentRows((ignoredTable, ignoredField) -> Optional.of("7"));
        parents.keep(Collections.singletonMap("POST /loans", Next.stopped("The client is not active")));
        assertAll(
                () -> assertThat(parents.of(CHARGES)).isEmpty(),
                () -> assertThat(parents.tableOf("POST /loans")).isEmpty());
    }
}
