package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.ScriptedApi.Rule;
import java.io.IOException;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

// Each create that needs a row another create makes, its operation as its document describes it, responded to by a
// server that applies the rules the real application applied with the bodies it recorded: the explorer gets a 2xx
// within a few rounds of the operation's fields
class ChainedCreatesReachA2xxTest {

    private static final int MOST = 60;
    private static final Pattern NUMBER = Pattern.compile("\\d+");

    // A savings account needs a savings product, and the application has none until the explorer makes one: the
    // product's key, which the insert generated, is what the account's lookup of its product finds
    @Test
    void createsASavingsAccountForAProductItsRowsHold() throws IOException {
        final ScriptedApi products = new ScriptedApi("savingsproducts");
        final ScriptedApi accounts = products.then("savingsaccounts");
        products.triesUntilA2xx(sent -> {
            products.inserted("productId", "3");
            return ScriptedApi.created("{\"resourceId\": 3}");
        }, 1);
        assertThat(accounts.triesUntilA2xx(ScriptedApi.server("{\"savingsId\": 1, \"resourceId\": 1}",
                new Rule(sent -> !NUMBER.matcher(sent.getOrDefault("productId", "")).matches(), 400,
                        "savingsaccounts-product-mandatory"),
                new Rule(sent -> !"3".equals(sent.get("productId")), 404, "savingsaccounts-product-missing")), MOST))
                .anyMatch(outcome -> outcome.startsWith("2"));
    }

    // A business rule between two fields' examples fails every try that sends both, with a 403 naming one in words
    @Test
    void leavesOutAnExampleA403SaysBreaksARule() throws IOException {
        final ScriptedApi api = new ScriptedApi("loanproducts");
        assertThat(api.triesUntilA2xx(ScriptedApi.server("{\"resourceId\": 1}",
                new Rule(sent -> sent.containsKey("fixedLength"), 403, "loanproducts-fixed-length-rule")),
                MOST)).anyMatch(outcome -> outcome.startsWith("2"));
    }

    // A loan needs a product the rows hold, and a version of the application drops fields its document still lists
    @Test
    void createsALoanForAProductItsRowsHoldLeavingOutFieldsTheApplicationDropped() throws IOException {
        final ScriptedApi products = new ScriptedApi("loanproducts");
        final ScriptedApi loans = products.then("loans");
        products.triesUntilA2xx(sent -> {
            products.inserted("productId", "5");
            return ScriptedApi.created("{\"resourceId\": 5}");
        }, 1);
        assertThat(loans.triesUntilA2xx(ScriptedApi.server("{\"loanId\": 1, \"resourceId\": 1}",
                new Rule(sent -> sent.keySet().stream().anyMatch(name -> name.startsWith("buyDownFee")
                        || name.startsWith("capitalizedIncome")), 400, "loans-fields-not-supported"),
                new Rule(sent -> !NUMBER.matcher(sent.getOrDefault("productId", "")).matches(), 400,
                        "loans-product-mandatory"),
                new Rule(sent -> !"5".equals(sent.get("productId")), 404, "loans-product-missing")), MOST))
                .anyMatch(outcome -> outcome.startsWith("2"));
    }
}
