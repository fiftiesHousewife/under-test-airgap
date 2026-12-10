package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A field the API document marks optional that the application's 400 said was missing gets a test of its own, beside
// its operation's: the first success's body without the field, expected to fail with why, tagged document-mismatch
class DocumentMismatchTestsTest {

    private static final String JAVA = "java/org/example/behaviours/";
    private static final String CREATED = "{\"method\":\"POST\",\"address\":\"/api/v1/offices\",\"values\":{},"
            + "\"given\":[],\"status\":200,\"ended_at\":\"/api/v1/offices\",\"statements\":[],"
            + "\"request\":{\"address\":\"/api/v1/offices\",\"content_type\":\"application/json\","
            + "\"body\":\"{\\\"name\\\":\\\"HQ\\\",\\\"parentId\\\":1}\"}}";

    private static Map<String, String> written(final Path folder, final String mismatches) throws IOException {
        Files.write(folder.resolve("explore.jsonl"), ("{\"summary\":{\"document_mismatches\":{" + mismatches
                + "}}}\n").getBytes(StandardCharsets.UTF_8));
        return BehaviourTestsTest.written(folder, CREATED);
    }

    private static String mismatchTest(final Map<String, String> sources) {
        return sources.entrySet().stream().filter(each -> each.getKey().endsWith("DocumentMismatchTest.java"))
                .map(Map.Entry::getValue).findFirst().orElse("");
    }

    @Test
    void writesTheSuccessWithoutTheFieldExpectedToFailWithWhy(@TempDir final Path folder) throws IOException {
        final Map<String, String> sources = written(folder, "\"POST /api/v1/offices\":[\"parentId\"]");
        assertAll(
                () -> assertThat(sources).containsKey(JAVA + "ExpectedToFail.java"),
                () -> assertThat(mismatchTest(sources)).contains("@Tag(\"document-mismatch\")",
                        "@ExpectedToFail(\"the API document marks parentId optional, and the application's 400 said"
                                + " it is missing\")",
                        "void acceptsABodyWithoutParentId()", "\"HQ\"", ".statusCode(200)")
                        .doesNotContain("\"parentId\""));
    }

    @Test
    void writesNoMismatchTestNorTheAnnotationForARouteWithoutOne(@TempDir final Path folder) throws IOException {
        final Map<String, String> sources = written(folder, "\"POST /api/v1/staff\":[\"officeId\"]");
        assertThat(sources.keySet()).noneMatch(name -> name.contains("DocumentMismatch")
                || name.endsWith("ExpectedToFail.java"));
    }

    @Test
    void namesTheTestForEachFieldInWordsAJavaNameCanHold() {
        assertThat(DocumentMismatchTests.nameWithout(Arrays.asList("parentId", "first-name", "tags[0].id")))
                .isEqualTo("acceptsABodyWithoutParentIdAndFirstNameAndTags0Id");
    }
}
