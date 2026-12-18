package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.TestApplications;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.parents.ParentRows;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.testbench.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// On the small lending API's document: its creates at the top level first, then the loan's charges once a loan is
// made, and never a POST that acts on one charge
class CreatesByDepthTest {

    private static final List<String> TOP_LEVEL = List.of("POST /api/account/reset-password/finish",
            "POST /api/account/reset-password/init", "POST /api/accounttransfers",
            "POST /api/accounttransfers/refundByTransfer", "POST /api/branches", "POST /api/centers",
            "POST /api/client-notes",
            "POST /api/client-visits", "POST /api/clients", "POST /api/delinquency/ranges",
            "POST /api/deposit-accounts", "POST /api/email/campaign",
            "POST /api/entityDatatableChecks",
            "POST /api/feeproducts",
            "POST /api/fixeddepositproducts", "POST /api/hooks", "POST /api/interoperation/quotes",
            "POST /api/interoperation/requests", "POST /api/interoperation/transfers",
            "POST /api/invitation-acceptances", "POST /api/loanproducts", "POST /api/loanpurposes",
            "POST /api/loans", "POST /api/loans/loanreassignment", "POST /api/offices", "POST /api/officetransactions",
            "POST /api/originators", "POST /api/payments",
            "POST /api/provisioningcriteria", "POST /api/receipts", "POST /api/repaymentplans",
            "POST /api/savingsaccounts",
            "POST /api/savingsimports",
            "POST /api/scheduler", "POST /api/search/advance", "POST /api/standinginstructions",
            "POST /api/standingorders", "POST /api/templates",
            "POST /api/termdeposits", "POST /api/termproducts", "POST /api/twofactor", "POST /api/twofactor/invalidate",
            "POST /api/twofactor/validate",
            "POST /api/users", "POST /api/working-capital-loan-products");

    @Test
    void runsTheTopLevelCreatesThenThoseUnderAnIdOnTheRowsTheirParentsMade() throws IOException {
        final List<Operation> operations = ApiDocument.operations(TestApplications.resource(SmallLending.class,
                "small-lending.json"), Urls.of("http://localhost:1/"));
        final List<List<String>> sets = new ArrayList<>();
        CreatesByDepth.run(operations, new ParentRows((ignoredTable, ignoredField) -> Optional.of("3")), creates -> {
            sets.add(creates.stream().map(Operation::key).sorted().collect(Collectors.toList()));
            final Map<String, Next> ended = new LinkedHashMap<>();
            creates.forEach(create -> ended.put(create.key(), Next.made(create.key())));
            return ended;
        });
        assertThat(sets).containsExactly(
                TOP_LEVEL,
                List.of("POST /api/loans/{loanId}/charges"));
    }

    @Test
    void endsACreateUnderAnIdWhoseParentMadeNoRowBlockedByThatParent() throws IOException {
        final List<Operation> operations = ApiDocument.operations(TestApplications.resource(SmallLending.class,
                "small-lending.json"), Urls.of("http://localhost:1/"));
        final Map<String, Next> ended = CreatesByDepth.run(operations,
                new ParentRows((ignoredTable, ignoredField) -> Optional.empty()), creates -> {
                    final Map<String, Next> stopped = new LinkedHashMap<>();
                    creates.forEach(create -> stopped.put(create.key(), Next.stopped("no")));
                    return stopped;
                });
        assertThat(ended.entrySet()).filteredOn(end -> end.getValue().getStep() == Next.Step.NOT_SENT).containsExactly(
                Map.entry("POST /api/loans/{loanId}/charges", Next.blocked("POST /api/loans")));
    }
}
