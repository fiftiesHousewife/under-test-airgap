package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A correction holds only for the operation whose response made it; a try that changed one field from its best blames
// that field, and another it names only once tries changing two different fields have named it; and a value the
// explore settings give a field isn't struck off it. A name a response gives as missing stands for the fields inside
// it when it is an object or an array of them, as the body has no field of that name to send
class CorrectionScopeTest {

    @Test
    void holdsACorrectionForItsOperationBlamesTheFieldATryChangedAndKeepsTheSettingsValues() throws IOException {
        final Route transfers = route("/accounttransfers");
        transfers.addField("transferDate", "");
        transfers.addField("dateFormat", "");
        final Route other = route("/loans");
        final Corrections corrections = new Corrections(Collections.singletonMap("transferDate", "01 January 2024"),
                (ignoredEndpoint, ignoredField) -> Optional.empty());
        corrections.newIn(transfers, invalidDate(transfers), Collections.singletonMap("transferDate", "2000-01-01"));
        corrections.newIn(transfers, invalidDate(transfers), Collections.singletonMap("transferDate",
                "01 January 2024"));
        transfers.tried(0, 400);
        transfers.tried(0, 400);
        corrections.newIn(transfers, invalidDate(transfers), Collections.singletonMap("transferDate", "airgap"));
        assertAll(
                () -> assertThat(corrections.valid(transfers, "transferDate", Arrays.asList("2000-01-01",
                        "01 January 2024", "airgap"))).containsExactly("01 January 2024", "airgap"),
                () -> assertThat(corrections.valid(other, "transferDate", Collections.singletonList("2000-01-01")))
                        .containsExactly("2000-01-01"));
    }

    @Test
    void blamesAFieldNamedAfterTriesThatChangedTwoDifferentFields() throws IOException {
        final Route products = route("/savingsproducts");
        products.addField("taxGroupId", "");
        products.addField("name", "");
        products.addField("currencyCode", "");
        final Corrections corrections = new Corrections(Collections.emptyMap(),
                (ignoredEndpoint, ignoredField) -> Optional.empty());
        products.tried(0, 400);
        products.tried(0, 400);
        corrections.newIn(products, noTaxGroup(products), Collections.singletonMap("taxGroupId", "1"));
        final boolean afterOne = corrections.valid(products, "taxGroupId", Arrays.asList("1", "2")).contains("1");
        products.tried(0, 400);
        corrections.newIn(products, noTaxGroup(products), Collections.singletonMap("taxGroupId", "1"));
        assertAll(
                () -> assertThat(afterOne).isTrue(),
                () -> assertThat(corrections.valid(products, "taxGroupId", Arrays.asList("1", "2")))
                        .containsExactly("2"));
    }

    private static Page noTaxGroup(final Route route) {
        return new Page(route.getUrl(), 400, "{\"errors\": [{\"parameterName\": \"taxGroupId\","
                + " \"developerMessage\": \"The parameter taxGroupId has value: 1 which is invalid\"}]}");
    }

    private static Page invalidDate(final Route route) {
        return new Page(route.getUrl(), 400, "{\"errors\": [{\"parameterName\": \"transferDate\","
                + " \"developerMessage\": \"The parameter transferDate has value: x which is invalid date\"}]}");
    }

    private static Route route(final String path) throws IOException {
        return Requests.of(ApiDocument.operations("{\"openapi\": \"3.0.3\", \"paths\": {\"" + path + "\":"
                + " {\"post\": {}}}}", Urls.of("http://localhost:8080/")).get(0), Collections.emptySet());
    }

    private static Route withAllocation() throws MalformedURLException {
        final Route route = new Route("POST", URI.create("http://localhost:8080/api/products").toURL());
        route.addField("name", "");
        route.addField("allocation.transactionType", "DEFAULT");
        route.addField("allocation.orders.rule", "PENALTY");
        route.addField("allocationNote", "");
        return route;
    }

    @Test
    void aMissingArrayOfObjectsStandsForTheFieldsInsideIt() throws MalformedURLException {
        final Route route = withAllocation();
        assertAll(
                () -> assertThat(Turns.fieldsIn(route, "allocation").collect(Collectors.toList()))
                        .containsExactly("allocation.transactionType", "allocation.orders.rule"),
                () -> assertThat(Turns.fieldsIn(route, "allocation.orders").collect(Collectors.toList()))
                        .containsExactly("allocation.orders.rule"),
                () -> assertThat(Turns.fieldsIn(route, "name").collect(Collectors.toList())).containsExactly("name"),
                () -> assertThat(Turns.fieldsIn(route, "currencyCode").collect(Collectors.toList()))
                        .containsExactly("currencyCode"));
    }
}
