package io.github.fiftieshousewife.airgap.testbench.explore.lending;

import io.github.fiftieshousewife.airgap.testbench.explore.lending.campaigns.EmailCampaigns;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.datatables.DatatableChecks;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.reassignments.LoanReassignments;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.accounting.FeeProducts;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.deposits.DepositAccounts;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.deposits.DepositProducts;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.deposits.TermDeposits;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.deposits.TermProducts;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.hooks.Hooks;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.instructions.StandingInstructions;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.offices.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.offices.Centers;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.offices.OfficeTransactions;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.offices.Offices;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.payments.Payments;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.payments.Receipts;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.quotes.Quotes;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.products.DelinquencyRanges;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.products.LoanPurposes;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.products.Products;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.products.ProvisioningCriteria;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.products.WorkingCapitalProducts;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.plans.RepaymentPlans;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.savings.InteropRequests;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.savings.InteropTransfers;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.savings.SavingsImports;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.savings.SavingsAccounts;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.searches.Searches;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.standingorders.StandingOrders;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.transfers.AccountTransfers;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.transfers.Refunds;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.users.AppUsers;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.users.PasswordResets;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

// The small lending API's creates at the top level, by path
final class LendingCreates {

    private LendingCreates() {
    }

    static Map<String, Create> of(final LendingTables tables, final Lending lending, final LendingRecord lines) {
        final Map<String, Create> creates = new HashMap<>();
        creates.put("/api/clients", lending::createClient);
        creates.put("/api/loans", lending::createLoan);
        creates.put("/api/client-notes", new Notes(tables, lines)::create);
        creates.put("/api/standingorders", StandingOrders.of(tables, lines));
        creates.put("/api/repaymentplans", RepaymentPlans.of(tables, lines));
        creates.put("/api/client-visits", new Visits(tables, lines)::create);
        creates.put("/api/offices", Offices.of(tables, lines));
        creates.put("/api/invitation-acceptances", new Invitations(tables, lines)::accept);
        creates.put("/api/templates", new Templates(tables, lines)::create);
        creates.put("/api/feeproducts", FeeProducts.of(tables, lines));
        creates.put("/api/loans/loanreassignment", LoanReassignments.of(tables, lines));
        creates.put("/api/entityDatatableChecks", DatatableChecks.of(tables, lines));
        creates.put("/api/search/advance", Searches.of(tables, lines));
        Stream.of(made(tables, lines), recorded(tables, lines), products(tables, lines),
                PasswordResets.of(lines)).forEach(creates::putAll);
        return creates;
    }

    // Those that record each request they serve, the command on a payment, transfers and centers, which record an
    // exception, and refunds
    private static Map<String, Create> recorded(final LendingTables tables, final LendingRecord lines) {
        return Map.of("/api/payments", Payments.of(tables, lines), "/api/payments/{id}",
                Payments.settling(tables, lines), "/api/receipts", Receipts.of(tables, lines),
                "/api/interoperation/transfers", InteropTransfers.of(tables, lines), "/api/centers",
                Centers.of(tables, lines), "/api/accounttransfers/refundByTransfer", Refunds.of(tables, lines));
    }

    // The products and what classifies their loans and their purposes, each made by a class in the products package
    private static Map<String, Create> products(final LendingTables tables, final LendingRecord lines) {
        return Map.of("/api/loanproducts", new Products(tables, lines)::create, "/api/working-capital-loan-products",
                new WorkingCapitalProducts(tables, lines)::create, "/api/provisioningcriteria",
                ProvisioningCriteria.of(tables, lines), "/api/delinquency/ranges", DelinquencyRanges.of(tables, lines),
                "/api/loanpurposes", LoanPurposes.of(tables, lines));
    }

    // Those each made by a class of its own in a package beside
    private static Map<String, Create> made(final LendingTables tables, final LendingRecord lines) {
        final Map<String, Create> creates = new HashMap<>();
        creates.put("/api/deposit-accounts", DepositAccounts.of(tables, lines));
        creates.put("/api/fixeddepositproducts", DepositProducts.of(tables, lines));
        creates.put("/api/savingsaccounts", new SavingsAccounts(tables, lines)::create);
        creates.put("/api/interoperation/requests", InteropRequests.of(tables, lines));
        creates.put("/api/savingsimports", SavingsImports.of(tables, lines));
        creates.put("/api/branches", Branches.of(tables, lines));
        creates.put("/api/termdeposits", TermDeposits.of(tables, lines));
        creates.put("/api/termproducts", TermProducts.of(tables, lines));
        creates.put("/api/accounttransfers", AccountTransfers.of(tables, lines));
        creates.put("/api/hooks", Hooks.of(tables, lines));
        creates.put("/api/users", AppUsers.of(tables, lines));
        creates.put("/api/officetransactions", OfficeTransactions.of(tables, lines));
        creates.put("/api/email/campaign", EmailCampaigns.of(tables, lines));
        creates.put("/api/interoperation/quotes", Quotes.of(tables, lines));
        creates.put("/api/standinginstructions", StandingInstructions.of(tables, lines));
        return creates;
    }
}
