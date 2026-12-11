package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.AbstractMap;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A field the document lists is kept as rejected only if the error is about it: an error naming another field, such
// as a name already taken, comes from the data the try met
class KeptRejectionsTest {

    // A rejection is kept only if its error is about the fields: names one, or names none
    @Test
    void keepsARejectionOnlyIfItsErrorIsAboutTheFields() {
        final OptionalCheck check = new OptionalCheck();
        final Map<String, String> sent = Collections.singletonMap("multiRow", "true");
        check.rejected(new AbstractMap.SimpleImmutableEntry<>(Collections.singletonList("multiRow"),
                Collections.emptyList()), sent, error("multiRow", "The parameter multiRow is not supported."));
        check.rejected(new AbstractMap.SimpleImmutableEntry<>(Collections.singletonList("multiRow"),
                Collections.emptyList()), sent, error("datatableName", "datatable.already.exists"));
        check.rejected(new AbstractMap.SimpleImmutableEntry<>(Collections.singletonList("multiRow"),
                Collections.emptyList()), sent, "{\"message\": \"Validation errors exist\"}");
        check.rejected(new AbstractMap.SimpleImmutableEntry<>(Collections.emptyList(), Collections.emptyList()),
                sent, "{\"message\": \"Validation errors exist\"}");
        assertThat(check.getRejections().stream().map(Rejection::getMessage).collect(Collectors.toList()))
                .containsExactly(error("multiRow", "The parameter multiRow is not supported."),
                        "{\"message\": \"Validation errors exist\"}");
    }

    private static String error(final String field, final String message) {
        return String.format(Locale.ROOT, "{\"errors\": [{\"parameterName\": \"%s\", \"developerMessage\": \"%s\"}]}",
                field, message);
    }
}
