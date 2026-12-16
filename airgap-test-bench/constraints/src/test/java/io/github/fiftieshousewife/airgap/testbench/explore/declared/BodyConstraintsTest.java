package io.github.fiftieshousewife.airgap.testbench.explore.declared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// The constraints Bean Validation declares on a body's class, found by its schema's name among the classes of that
// name by the fields the document lists
class BodyConstraintsTest {

    private static final String BODY = "PostTransferRequest";

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static BodyConstraints constraints() throws URISyntaxException {
        final File classes = new File(BodyConstraintsTest.class.getProtectionDomain().getCodeSource().getLocation()
                .toURI());
        return new BodyConstraints(new ClassPathFiles(Collections.singletonList(classes)));
    }

    private static Map<String, String> limits(final String... keysAndValues) {
        final Map<String, String> limits = new LinkedHashMap<>();
        for (int at = 0; at < keysAndValues.length; at += 2) {
            limits.put(keysAndValues[at], keysAndValues[at + 1]);
        }
        return limits;
    }

    @Test
    @DisplayName("Each property of the body's class and its superclass, with its constraints and the JSON type of its"
            + " Java type; text has none")
    void readsEachConstrainedOrTypedPropertyOfTheClassHoldingTheBodysFieldsAndItsSuperclass()
            throws URISyntaxException {
        assertThat(constraints().of(BODY, Arrays.asList("officeId", "currencyCode", "termInMonths", "amount",
                "count", "country", "tags", "note"))).containsOnly(
                entry("officeId", new Declared(true, limits("type", "integer"), List.of())),
                entry("currencyCode", new Declared(true, limits("minLength", "1", "maxLength", "3"), List.of())),
                entry("termInMonths", new Declared(false, limits("type", "integer", "minimum", "1", "maximum", "36"),
                        List.of())),
                entry("amount", new Declared(false, limits("type", "number", "exclusiveMinimum", "0"), List.of())),
                entry("count", new Declared(false, limits("type", "integer", "exclusiveMinimum", "0"), List.of())),
                entry("country", new Declared(false, limits("pattern", "[A-Z]{2}"), List.of())),
                entry("tags", new Declared(false, limits("type", "array"), List.of())));
    }

    @Test
    void readsTheOtherClassOfTheSameNameWhenItHoldsTheFields() throws URISyntaxException {
        assertThat(constraints().of(BODY, Arrays.asList("reference", "channel")))
                .containsOnly(entry("reference", new Declared(true, limits(), List.of())));
    }

    @Test
    void readsNoneWhenNoClassOfTheNameHoldsHalfTheFields() throws URISyntaxException {
        assertThat(constraints().of(BODY, Arrays.asList("reference", "payee", "payer", "purpose"))).isEmpty();
    }
}
