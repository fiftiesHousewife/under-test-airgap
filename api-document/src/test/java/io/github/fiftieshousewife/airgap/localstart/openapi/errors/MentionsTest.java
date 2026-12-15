package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.LinkedHashSet;
import org.junit.jupiter.api.Test;

// A field is mentioned when a text in the response holds its name, or a nested name's first part, as a whole word, of
// an error, an object with a naming key, unless the error names a sent field under that key, which it then names alone;
// a word inside another, as id in identifier, is no mention
class MentionsTest {

    @Test
    void namesTheFieldsATextInTheResponseHoldsAsWholeWords() {
        final String response = "{\"errors\": [{\"developerMessage\": \"registeredTableName and data parameters must"
                + " be present in each list items in datatables\", \"parameterName\": \"id\"},"
                + " {\"developerMessage\": \"The parameter `fullname` cannot also be provided when `firstname` is"
                + " populated\", \"parameterName\": \"fullname\", \"args\": [{\"value\": \"firstname\"}]},"
                + " {\"developerMessage\": \"Group with identifier 1 does not exist\"}]}";
        assertThat(Mentions.of(response, new LinkedHashSet<>(Arrays.asList("datatables.registeredTableName",
                "fullname", "groupId", "firstname")))).containsExactlyInAnyOrder("datatables.registeredTableName",
                "fullname");
    }

    @Test
    void namesAFieldATextHoldsInWordsAsWellAsByName() {
        final String response = "{\"errors\": [{\"developerMessage\": \"Fixed Length configuration is only allowed"
                + " with advanced-payment-allocation-strategy strategy\", \"parameterName\": \"id\"}]}";
        assertThat(Mentions.of(response, new LinkedHashSet<>(Arrays.asList("fixedLength", "fixed", "length_type",
                "allowFixedLength", "strategyCode")))).containsExactlyInAnyOrder("fixedLength", "fixed");
    }
}
