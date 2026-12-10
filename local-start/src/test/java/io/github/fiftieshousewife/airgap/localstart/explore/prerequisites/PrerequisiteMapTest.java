package io.github.fiftieshousewife.airgap.localstart.explore.prerequisites;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The rows each failing endpoint needs first, from a mapping alone: a loan's read waits on a loan, whose create waits
// on a product, whose create fails for a reason of its own; a client's create succeeded, so its table ends a chain,
// to be made first again from the same starting rows; a lookup no field reached starts no chain
class PrerequisiteMapTest {

    private static PrerequisiteMap loans() {
        return PrerequisiteMap.of(new MappingBuilder()
                .failed("GET /loans/{loanId}", 404).looksUp("loanId", "loans").foundNoRow("loans", "loanId")
                        .foundNoRow("jobs")
                .failed("POST /loans", 404).foundNoRow("products", "productId").foundNoRow("clients", "clientId")
                .failed("GET /products/{productId}", 404).looksUp("productId", "products")
                        .foundNoRow("products", "productId")
                .failed("POST /products", 400)
                .succeeded("POST /clients").wrote("clients")
                .failed("GET /currencies/{code}", 404).looksUp("code", "currencies").foundNoRow("currencies", "code")
                .map(), Collections.singleton("offices"));
    }

    @Test
    void followsEachCreatesOwnEmptyLookupsToTheFirstRowsToMake() {
        assertAll(
                () -> assertThat(loans().firstRows()).containsExactly(
                        "3 endpoints wait on products: POST /products (paired)",
                        "2 endpoints wait on clients: POST /clients (made)",
                        "1 endpoint waits on currencies: SQL"),
                () -> assertThat(loans().chainOf("GET /loans/{loanId}")).containsExactly(
                        "loans, by loanId: POST /loans (paired)",
                        "  clients, by clientId: POST /clients (made)",
                        "  products, by productId: POST /products (paired)"));
    }

    @Test
    void endsAChainAtATableAlreadyInIt() {
        assertThat(PrerequisiteMap.of(new MappingBuilder()
                .failed("POST /a", 404).foundNoRow("b", "bId")
                .failed("GET /a/{aId}", 404).looksUp("aId", "a")
                .failed("POST /b", 404).foundNoRow("a", "aId")
                .failed("GET /b/{bId}", 404).looksUp("bId", "b")
                .map(), Collections.emptySet()).chainOf("POST /a")).containsExactly(
                        "b, by bId: POST /b (paired)",
                        "  a, by aId: POST /a (paired)");
    }

    // A run that made a product first by chance finds only the loan create's need of a client; the next run would send
    // it before the product's create unless the map keeps the earlier run's need
    @Test
    void keepsTheNeedsAnEarlierRunsMapFoundAndCountsOnlyThisRunsWaitingEndpoints() {
        final Map<?, ?> earlier = (Map<?, ?>) JsonText.parse(loans().json());
        final PrerequisiteMap now = PrerequisiteMap.of(new MappingBuilder()
                .failed("POST /loans", 404).foundNoRow("clients", "clientId")
                .succeeded("POST /clients").wrote("clients")
                .map(), Collections.emptySet()).with(earlier);
        assertAll(
                () -> assertThat(now.chainOf("POST /loans")).containsExactly(
                        "clients, by clientId: POST /clients (made)",
                        "products, by productId: POST /products (paired)"),
                () -> assertThat(now.chainOf("GET /currencies/{code}")).containsExactly("currencies, by code: SQL"),
                () -> assertThat(now.firstRows()).containsExactly(
                        "1 endpoint waits on clients: POST /clients (made)",
                        "1 endpoint waits on products: POST /products (paired)"));
    }
}
