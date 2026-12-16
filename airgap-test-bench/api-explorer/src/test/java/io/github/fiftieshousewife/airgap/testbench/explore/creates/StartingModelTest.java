package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.TestApplications;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.BodyConstraints;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.StartingRules;
import io.github.fiftieshousewife.airgap.testbench.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// Each create's starting model holds what the fields the explorer sends today are built from: for each field of
// every create of the small lending API, whether it is required, its limits and its closed set agree
class StartingModelTest {

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static BodyConstraints lendingClasses() throws URISyntaxException {
        return new BodyConstraints(new ClassPathFiles(Collections.singletonList(
                new File(SmallLending.class.getProtectionDomain().getCodeSource().getLocation().toURI()))));
    }

    private static List<String> disagreements(final Operation operation, final BodyConstraints code,
            final List<Field> compared) {
        final Map<String, Declared> declared = code.of(operation);
        final Map<String, Field> fields = OperationCreates.builder()
                .paths(ignored -> Collections.emptyMap())
                .examples(new DocumentExamples(Collections.emptyList()))
                .build()
                .fieldsOf(operation, declared);
        final CreateRules model = StartingRules.of(operation, declared, fields.keySet());
        final Map<String, Declared> limits = model.limitsByPath(fields.keySet(), Collections.emptyMap());
        compared.addAll(fields.values());
        final List<String> disagreements = new ArrayList<>();
        fields.forEach((path, field) -> disagreement(field, model, limits.get(path))
                .ifPresent(found -> disagreements.add(operation.key() + " " + path + ": " + found)));
        return disagreements;
    }

    private static Optional<String> disagreement(final Field field, final CreateRules model, final Declared limits) {
        final String path = field.getName();
        final boolean required = model.decided(path, "required", Collections.emptyMap()).isPresent();
        final Map<String, String> modelLimits = Optional.ofNullable(limits)
                .map(Declared::getLimits)
                .orElse(Collections.emptyMap());
        final List<String> closedSet = model.decided(path, "enum", Collections.emptyMap())
                .map(Rule::getValues)
                .orElse(Collections.emptyList());
        final boolean agrees = required == field.isRequired() && modelLimits.equals(field.getLimits())
                && closedSet.equals(new ArrayList<>(field.getAllowed()));
        return agrees ? Optional.empty() : Optional.of(field + " / " + required + modelLimits + closedSet);
    }

    @Test
    void agreesWithEachFieldTheCreatesBuildForEveryCreateOfTheSmallLendingApi()
            throws IOException, URISyntaxException {
        final BodyConstraints code = lendingClasses();
        final List<String> disagreements = new ArrayList<>();
        final List<Field> compared = new ArrayList<>();
        ApiDocument.operations(TestApplications.resource(SmallLending.class, "small-lending.json"),
                        Urls.of("http://localhost:1/"))
                .stream()
                .filter(operation -> operation.key().startsWith("POST "))
                .forEach(operation -> disagreements.addAll(disagreements(operation, code, compared)));
        assertAll(
                () -> assertThat(disagreements).isEmpty(),
                () -> assertThat(compared).anyMatch(Field::isRequired),
                () -> assertThat(compared).anyMatch(field -> !field.getLimits().isEmpty()),
                () -> assertThat(compared).anyMatch(field -> !field.getAllowed().isEmpty()));
    }
}
