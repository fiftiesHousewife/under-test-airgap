package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The most characters a 400 says each field sent takes, in the wordings applications and validators use; an error
// about something else gives none
class LengthLimitsTest {

    private static Map<String, String> sent(final String... names) {
        final Map<String, String> sent = new LinkedHashMap<>();
        for (final String name : names) {
            sent.put(name, "value of " + name);
        }
        return sent;
    }

    // A Java API's, Bean Validation's @Size and Hibernate's @Length, and Rails' wordings of a field's length limit
    @Test
    void readsTheMostCharactersEachFieldNamedTakes() {
        final String response = "{\"errors\": [{\"parameterName\": \"shortName\", \"defaultUserMessage\":"
                + " \"The parameter `shortName` exceeds max length of 4.\"}, {\"field\": \"code\", \"message\":"
                + " \"size must be between 0 and 2\"}, {\"field\": \"name\", \"message\": \"is too long (maximum is"
                + " 30 characters)\"}, {\"field\": \"note\", \"message\": \"must not be blank\"},"
                + " {\"parameterName\": \"currencyCode\", \"defaultUserMessage\": \"The parameter 'currencyCode'"
                + " exceeds the maximum size of 3 characters\"}]}";
        assertThat(Rejections.mostCharacters(response, sent("shortName", "code", "name", "note", "currencyCode")))
                .containsExactly(entry("shortName", 4), entry("code", 2), entry("name", 30), entry("currencyCode", 3));
    }
}
