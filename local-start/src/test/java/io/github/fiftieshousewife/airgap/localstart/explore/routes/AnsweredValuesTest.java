package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.MalformedURLException;
import java.net.URI;
import java.util.AbstractMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A response's values are kept by name, and an id also under its resource's name, as a path's parameter has it.
class AnsweredValuesTest {

    private static List<Map.Entry<String, String>> answered(final String path, final String body)
            throws MalformedURLException {
        return AnsweredValues.of(new Page(URI.create("http://localhost:8080" + path).toURL(), 200, body));
    }

    private static Map.Entry<String, String> value(final String name, final String given) {
        return new AbstractMap.SimpleImmutableEntry<>(name, given);
    }

    @Test
    void keepsAnIdUnderItsResourcesNameAsWell() throws MalformedURLException {
        final List<Map.Entry<String, String>> clients = answered("/api/v1/clients",
                "{\"resourceId\": 7, \"name\": \"Ann\"}");
        assertAll(
                () -> assertThat(clients).containsExactly(value("resourceId", "7"), value("clientId", "7"),
                        value("name", "Ann")),
                () -> assertThat(answered("/api/v1/categories/3", "{\"id\": 3}")).contains(value("categoryId", "3")),
                () -> assertThat(answered("/", "{\"id\": 1}")).containsExactly(value("id", "1")));
    }
}
