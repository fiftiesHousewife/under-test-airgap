package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.TestApplications;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.BodyConstraints;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TypedByCodeTest {

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static BodyConstraints testClasses() throws URISyntaxException {
        return new BodyConstraints(new ClassPathFiles(Collections.singletonList(
                new File(PlannedBody.class.getProtectionDomain().getCodeSource().getLocation().toURI()))));
    }

    @Test
    @DisplayName("A field is typed as its body class reads it, over the document's type; text keeps the document's")
    void typesAFieldAsItsBodyClassReadsIt() throws IOException, URISyntaxException {
        final Operation operation = ApiDocument.operations(TestApplications.resource(PlannedBody.class,
                "typed-by-code.json"), Urls.of("http://localhost:1/")).get(0);
        final Map<String, Field> fields = OperationCreates.builder()
                .paths(ignored -> Collections.emptyMap())
                .examples(new DocumentExamples(Collections.emptyList()))
                .build()
                .fieldsOf(operation, testClasses().of(operation));

        assertAll(
                () -> assertThat(fields.get("plannedGraceDays").getType()).isEqualTo("integer"),
                () -> assertThat(fields.get("plannedLabel").getType()).isEqualTo("string"));
    }
}
