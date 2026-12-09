package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.MalformedURLException;
import java.net.URI;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

// A response's values are kept by name, and an id also under its resource's name, as a path's parameter has it: one
// under id, or under any key that holds a key the request's insert generated
// Values shown are kept by name, any case, a few each and never a template's.
class AnsweredValuesTest {
    private static List<Map.Entry<String, String>> answered(final String path, final String body)
            throws MalformedURLException {
        return AnsweredValues.of(page(path, body), Collections.emptySet());
    }

    private static Page page(final String path, final String body) throws MalformedURLException {
        return new Page(URI.create("http://localhost:8080" + path).toURL(), 200, body);
    }

    private static Map.Entry<String, String> value(final String name, final String given) {
        return new AbstractMap.SimpleImmutableEntry<>(name, given);
    }

    @Test
    void keepsAnIdUnderItsResourcesNameAsWell() throws MalformedURLException {
        final Page created = page("/api/v1/clients", "{\"entityKey\": 7, \"officeId\": 1, \"name\": \"Ann\"}");
        assertAll(
                () -> assertThat(AnsweredValues.of(created, Collections.singleton("7"))).containsExactly(
                        value("entityKey", "7"), value("clientId", "7"), value("officeId", "1"), value("name", "Ann")),
                () -> assertThat(AnsweredValues.idsOf(created, Collections.singleton("7")))
                        .containsExactly(value("clientId", "7")),
                () -> assertThat(AnsweredValues.idsOf(created, Collections.emptySet())).isEmpty(),
                () -> assertThat(answered("/api/v1/categories/3", "{\"id\": 3}")).contains(value("categoryId", "3")),
                () -> assertThat(answered("/", "{\"id\": 1}")).containsExactly(value("id", "1")));
    }

    // An order's storeId may equal a key generated for a line in another table, so it isn't the order's id
    @Test
    void takesAsTheIdMadeOnlyTheGeneratedKeyUnderIdOrTheOnlyOneHeld() throws MalformedURLException {
        final Page order = page("/orders", "{\"id\": 5, \"storeId\": 1, \"quantity\": 1}");
        final Page twoHeld = page("/orders", "{\"orderKey\": 5, \"storeId\": 1}");
        final Set<String> generated = new HashSet<>(Arrays.asList("5", "1"));
        assertAll(
                () -> assertThat(AnsweredValues.idsOf(order, generated)).containsExactly(value("orderId", "5")),
                () -> assertThat(AnsweredValues.idsOf(twoHeld, generated)).isEmpty());
    }

    @Test
    void keepsWhatWasShownByNameAndNeverATemplatesText() {
        final Seen seen = new Seen();
        seen.offer("officeId", "1");
        seen.offer("OFFICEID", "2");
        seen.offer("officeId", "${office.id}");
        assertThat(seen.under(Collections.singleton("officeid"))).containsExactly("1", "2");
    }
}
