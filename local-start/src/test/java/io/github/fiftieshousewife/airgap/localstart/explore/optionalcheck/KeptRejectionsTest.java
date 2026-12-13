package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.AbstractMap;
import java.util.Collections;
import java.util.LinkedHashMap;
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

    // A coverage chop settles a rejection on its control, a 2xx with the field left out, so the rejection keeps the
    // values and the error of the try that failed before it
    @Test
    void keepsTheValuesAndTheErrorOfTheTryThatFailedNotOfTheControl() {
        final OptionalCheck check = new OptionalCheck();
        final Map<String, String> failed = new LinkedHashMap<>();
        failed.put("name", "ag12ab");
        failed.put("multiRow", "true");
        final String error = error("multiRow", "The parameter multiRow is not supported.");
        check.after(Answer.of(400, error), failed, Collections.emptyList());
        final Map<String, String> control = Collections.singletonMap("name", "ag12ab");
        check.after(Answer.of(201, "{\"id\": 1}"), control, Collections.emptyList());
        check.rejected(new AbstractMap.SimpleImmutableEntry<>(Collections.singletonList("multiRow"),
                Collections.emptyList()), control, "{\"id\": 1}");
        final Rejection kept = check.getRejections().get(0);
        assertThat(kept.getFields().toString() + " " + kept.getMessage())
                .isEqualTo("{multiRow=true} " + error);
    }

    // An error from a request that broke a unique key, such as a database's data integrity error, is about the run's
    // data: the same body gets a 2xx where the value isn't taken
    @Test
    void keepsNoRejectionWhoseFailedTryBrokeAUniqueKey() {
        final OptionalCheck check = new OptionalCheck();
        final Map<String, String> failed = Collections.singletonMap("externalId", "EXT-1");
        check.after(Answer.of(403, "{\"developerMessage\": \"The request caused a data integrity issue\"}")
                .withUniqueKeyBroken(true), failed, Collections.emptyList());
        check.after(Answer.of(200, "{}"), Collections.emptyMap(), Collections.emptyList());
        check.rejected(new AbstractMap.SimpleImmutableEntry<>(Collections.singletonList("externalId"),
                Collections.emptyList()), Collections.emptyMap(), "{}");
        assertThat(check.getRejections()).isEmpty();
    }

    private static String error(final String field, final String message) {
        return String.format(Locale.ROOT, "{\"errors\": [{\"parameterName\": \"%s\", \"developerMessage\": \"%s\"}]}",
                field, message);
    }
}
