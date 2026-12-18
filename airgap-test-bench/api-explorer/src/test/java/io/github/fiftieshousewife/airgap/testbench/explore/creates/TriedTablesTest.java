package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TriedTablesTest {

    @Test
    @DisplayName("The tables a try's code saves in are kept only until a try reaches an INSERT")
    void keepsTheTablesSavedByCodeOnlyUntilAnInsertIsReached() {
        final TriedTables tables = new TriedTables();
        tables.after(null, () -> Collections.singleton("m_loan"));
        tables.after("m_loan", () -> Collections.singleton("m_note"));
        tables.after(null, () -> Collections.singleton("m_charge"));

        assertAll(
                () -> assertThat(tables.reached()).isEqualTo("m_loan"),
                () -> assertThat(tables.saved()).containsExactly("m_loan"));
    }
}
