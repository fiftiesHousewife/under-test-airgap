package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A 400 whose errors name no field but say a setting is required, with the setting's key only among the error's
// arguments, as an application whose settings are a map of text responds, asks for each key in the one object sent
// empty; with no object sent empty, or an error that says nothing is missing, it asks for none
class MapKeysTest {

    private static final String NOT_PROVIDED = "{\"errors\": [{\"developerMessage\": \"Failed data validation due to:"
            + " required.config.field.not.provided.\", \"args\": [{\"value\": \"Payload URL\", \"type\": \"string\"},"
            + " {\"value\": []}]},"
            + " {\"developerMessage\": \"required.config.field.not.provided.\", \"args\": [{\"value\": \"Content"
            + " Type\"}]}]}";

    private static Map<String, String> sent(final String config) {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("name", "Web");
        sent.put("config", config);
        return sent;
    }

    @Test
    void asksForEachKeyTheErrorsArgumentsHoldInTheObjectSentEmpty() {
        final String invalid = "{\"errors\": [{\"developerMessage\": \"The value is invalid\", \"args\": [{\"value\":"
                + " \"Payload URL\"}]}]}";
        assertAll(() -> assertThat(MapKeys.toSend(NOT_PROVIDED, sent("{}")))
                        .containsExactly("config.Payload URL", "config.Content Type"),
                () -> assertThat(MapKeys.toSend(NOT_PROVIDED, sent("Web"))).isEmpty(),
                () -> assertThat(MapKeys.toSend(invalid, sent("{}"))).isEmpty());
    }
}
