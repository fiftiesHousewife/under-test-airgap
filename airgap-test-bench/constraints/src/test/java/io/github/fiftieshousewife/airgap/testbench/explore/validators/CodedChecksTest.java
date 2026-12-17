package io.github.fiftieshousewife.airgap.testbench.explore.validators;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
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

// The constraints a validator class's checks put on each field, read whole from its class file: a check's meaning is
// the comparison on the path to an error, and the field is named by a setter on the chain, by the error's own
// argument, or by the getter its value was read through
class CodedChecksTest {

    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.testbench.explore.validators.fixture.";

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static Map<String, Declared> in(final String validator) throws URISyntaxException {
        final File classes = new File(CodedChecksTest.class.getProtectionDomain().getCodeSource().getLocation()
                .toURI());
        return new CodedChecks(new ClassPathFiles(Collections.singletonList(classes))).in(FIXTURE + validator);
    }

    private static Declared declared(final boolean required, final List<String> allowed, final String... limits) {
        final Map<String, String> byKey = new LinkedHashMap<>();
        for (int at = 0; at < limits.length; at += 2) {
            byKey.put(limits[at], limits[at + 1]);
        }
        return new Declared(required, byKey, allowed);
    }

    @Test
    void readsEachChainOfABuilderByItsSettersInTheValidatorAndWhereItPassesTheBuilder() throws URISyntaxException {
        assertThat(in("LoanValidator")).containsOnly(
                entry("name", declared(true, List.of(), "maxLength", "100")),
                entry("termInMonths", declared(false, List.of(), "minimum", "1", "maximum", "36")),
                entry("frequency", declared(true, Arrays.asList("0", "1", "2"))),
                entry("indexed", declared(true, Arrays.asList("true", "false"))),
                entry("currency", declared(false, List.of(), "maxLength", "3")),
                entry("graceDays", declared(false, List.of(), "minimum", "1")),
                entry("charges.amount", declared(false, List.of(), "minimum", "0")),
                entry("collateralReference", declared(false, List.of(), "maxLength", "20")));
    }

    @Test
    void readsEachCheckInTheValidatorItselfByTheFieldItsErrorRejects() throws URISyntaxException {
        assertThat(in("PetValidator")).containsOnly(
                entry("name", declared(true, List.of(), "minLength", "1", "maxLength", "30")),
                entry("age", declared(false, List.of(), "maximum", "40")));
    }

    @Test
    void readsEachPreconditionByTheGetterItsValueWasReadThrough() throws URISyntaxException {
        assertThat(in("TransferService")).containsOnly(
                entry("amount", declared(false, List.of(), "minimum", "1")),
                entry("reference", declared(false, List.of(), "maxLength", "20")));
    }

    @Test
    @DisplayName("A getter on each item of a list read in a loop is read by its property")
    void readsAGetterOnEachItemOfAList() throws URISyntaxException {
        assertThat(in("BatchService")).containsOnly(entry("amount", declared(false, List.of(), "minimum", "1")));
    }
}
