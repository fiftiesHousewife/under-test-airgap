package io.github.fiftieshousewife.airgap.testbench.explore.creates.parents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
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

    @Test
    void givesAPathFieldWhosePathBeforeIsNoCreateTheRowOfTheCreateItsNearestPartNames() {
        final ParentRows parents = new ParentRows((table, field) -> Optional.of(table + "." + field));
        parents.keep(Map.of("POST /clients", Next.made("m_client"), "POST /loans", Next.made("m_loan")));
        assertAll(
                () -> assertThat(parents.of("POST /client/{clientId}/addresses"))
                        .containsExactly(entry("clientId", "m_client.clientId")),
                () -> assertThat(parents.of("POST /loans/external-id/{loanExternalId}/charges"))
                        .containsExactly(entry("loanExternalId", "m_loan.loanExternalId")),
                () -> assertThat(parents.unmade("POST /{entityType}/{entityId}/notes")).isEqualTo("POST "));
    }

    @Test
    void readsNoParentPastAnotherFieldNorForACreateThatRanAndFailed() {
        final ParentRows parents = new ParentRows((table, field) -> Optional.of(table + "." + field));
        final Map<String, Next> ended = new LinkedHashMap<>();
        ended.put("POST /loans/{loanId}/transactions", Next.stopped("The loan is not active"));
        ended.put("POST /savingsaccounts/{savingsId}/transactions", Next.made("m_savings_transaction"));
        ended.put("POST /charges", Next.made("m_charge"));
        ended.put("POST /loans/{loanId}/charges", Next.blocked("POST /loans"));
        ended.put("POST /datatables", Next.made("x_registered_table"));
        parents.keep(ended);
        assertAll(
                () -> assertThat(parents.of("POST /loans/{loanId}/transactions/{transactionId}/undo"))
                        .doesNotContainKey("transactionId"),
                () -> assertThat(parents.of("POST /loans/{loanId}/charges/{loanChargeId}/adjustment"))
                        .doesNotContainKey("loanChargeId"),
                () -> assertThat(parents.of("POST /datatables/{datatable}/{apptableId}"))
                        .doesNotContainKey("apptableId"));
    }
}
