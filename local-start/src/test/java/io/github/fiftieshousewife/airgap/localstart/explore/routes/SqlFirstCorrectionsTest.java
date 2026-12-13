package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.LastRequest;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A value the request's SQL shows a lookup found no row for is struck for its field, as is one the response's wording
// names
class SqlFirstCorrectionsTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.3\", \"paths\": {\"/orders\": {\"post\":"
            + " {\"requestBody\": {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\","
            + " \"properties\": {\"productId\": {\"type\": \"integer\"}, \"storeId\": {\"type\": \"integer\"}}}}}}}}}}";
    private static final String WORDING = "{\"errors\": [{\"developerMessage\": \"Store with identifier 3 does not"
            + " exist\"}]}";

    private static Route route() throws IOException {
        return Requests.of(ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
    }

    private static Map<String, String> sent() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("productId", "3");
        sent.put("storeId", "3");
        return sent;
    }

    private static SqlFacts notFound(final String... fields) {
        return new SqlFacts() {
            @Override
            public Optional<List<String>> apply(final String endpoint, final String field) {
                return Optional.empty();
            }

            @Override
            public LastRequest last() {
                return LastRequest.builder().notFound(new LinkedHashSet<>(Arrays.asList(fields))).build();
            }
        };
    }

    @Test
    void strikesTheValueTheSqlShowsFoundNoRowAsWellAsTheOneTheResponseNames() throws IOException {
        final Route bySql = route();
        final Corrections fromSql = new Corrections(Collections.emptyMap(), notFound("productId"));
        fromSql.newIn(bySql, new Page(bySql.getUrl(), 404, WORDING), sent());
        final Route byWords = route();
        final Corrections fromWords = new Corrections(Collections.emptyMap(), notFound());
        fromWords.newIn(byWords, new Page(byWords.getUrl(), 404, WORDING), sent());
        final List<String> values = Arrays.asList("3", "4");
        assertAll(
                () -> assertThat(fromSql.valid(bySql, "productId", values)).containsExactly("4"),
                () -> assertThat(fromSql.valid(bySql, "storeId", values)).containsExactly("4"),
                () -> assertThat(fromWords.valid(byWords, "storeId", values)).containsExactly("4"),
                () -> assertThat(fromWords.valid(byWords, "productId", values)).containsExactly("3", "4"));
    }

    // The SQL shows which field's value found no row, so the field is struck whichever field the try changed; a field
    // only the wording names is struck when the try changed it
    @Test
    void strikesTheValueTheSqlShowsWhicheverFieldTheTryChanged() throws IOException {
        final Route route = route();
        route.tried(0, 400);
        route.tried(0, 400);
        final Corrections corrections = new Corrections(Collections.emptyMap(), notFound("productId"));
        corrections.newIn(route, new Page(route.getUrl(), 404, "{}"), sent());
        assertThat(corrections.valid(route, "productId", Arrays.asList("3", "4"))).containsExactly("4");
    }

    // A lookup that found no row may be the good outcome, as a check that an email isn't taken is, so a 400 naming
    // another field strikes nothing the SQL shows
    @Test
    void trustsAnEmptyLookupOnlyWhenTheResponseNamesNoOtherField() throws IOException {
        final Route route = route();
        final Corrections corrections = new Corrections(Collections.emptyMap(), notFound("productId"));
        corrections.newIn(route, new Page(route.getUrl(), 400, "{\"errors\": [{\"field\": \"name\","
                + " \"message\": \"must not be blank\"}]}"), sent());
        assertThat(corrections.valid(route, "productId", Arrays.asList("3", "4"))).containsExactly("3", "4");
    }
}
