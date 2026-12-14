package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// An application may put a parser's message where a field's name goes
class ErrorEntriesTest {

    @Test
    void readsNoFieldFromANameThatIsASentence() {
        assertThat(ErrorEntries.of("{\"errors\": [{\"parameterName\": \"Text '01 January 2024' could not be parsed at"
                + " index 0\"}, {\"parameterName\": \"items[0].name\"}]}")).extracting(ErrorEntry::getName)
                .containsOnly("", "items[0].name");
    }
}
