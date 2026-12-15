package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A field the API document marks optional that the application needs gets a test of its own, beside
// its operation's: the first success's body without the field, expected to fail with why, tagged document-mismatch;
// and so does a field its description gives as mandatory that nothing reads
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
                        "@ExpectedToFail(\"the API document marks parentId optional, and the application rejects a"
                                + " request without it\")",
                        "void acceptsABodyWithoutParentId()", "\"HQ\"", ".statusCode(200)")
                        .doesNotContain("\"parentId\""));
    }

    // A field the operation's description gives as mandatory that its schema doesn't list and nothing reads: the first
    // success, which lacked it, sent again expecting the 4xx the description promises
    @Test
    void writesTheSuccessExpectingA4xxForAMandatoryFieldNothingReads(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("explore-results.jsonl"), ("{\"create\":\"POST /api/v1/offices\",\"ended\":"
                + "\"made\",\"tries\":1,\"unread_mandatory\":[\"entities\"]}\n").getBytes(StandardCharsets.UTF_8));
        assertThat(mismatchTest(BehaviourTestsTest.written(folder, CREATED))).contains("@Tag(\"document-mismatch\")",
                "@ExpectedToFail(\"the API document's description gives entities as mandatory, its schema doesn't"
                        + " list it, and the application doesn't read it\")", "void rejectsABodyWithoutEntities()",
                "Matchers.greaterThanOrEqualTo(400)", "\"parentId\"");
    }

    // An application may read a body's field from a query parameter of another name, and its 400 name the body's
    // field: the test leaves out each field the explorer's check left out, in the query too
    @Test
    void leavesTheFieldsOutOfTheQueryToo(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("explore.jsonl"), ("{\"summary\":{\"document_mismatches\":{\"POST"
                + " /api/v1/offices\":[\"parentId\",\"type\"]}}}\n").getBytes(StandardCharsets.UTF_8));
        final Map<String, String> sources = BehaviourTestsTest.written(folder, CREATED.replace(
                "\"request\":{\"address\":\"/api/v1/offices\"",
                "\"request\":{\"address\":\"/api/v1/offices?type=1&page=2\""));
        assertThat(mismatchTest(sources)).contains(".post(\"/api/v1/offices?page=2\")").doesNotContain("type=1");
    }

    @Test
    void writesNoMismatchTestNorTheAnnotationForARouteWithoutOne(@TempDir final Path folder) throws IOException {
        final Map<String, String> sources = written(folder, "\"POST /api/v1/staff\":[\"officeId\"]");
        assertThat(sources.keySet()).noneMatch(name -> name.contains("DocumentMismatch")
                || name.endsWith("ExpectedToFail.java"));
    }

    // A route the explorer met only a server error from has no success to send again without the fields
    @Test
    void writesNoMismatchTestForARouteWithOnlyAServerError(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("explore.jsonl"), ("{\"summary\":{\"document_mismatches\":{\"POST"
                + " /api/v1/offices\":[\"parentId\"]}}}\n").getBytes(StandardCharsets.UTF_8));
        final Map<String, String> sources = BehaviourTestsTest.written(folder, CREATED.replace("\"status\":200",
                "\"status\":500,\"reason\":\"java.lang.NumberFormatException\""));
        assertThat(sources.keySet()).noneMatch(name -> name.contains("DocumentMismatch"));
    }

    @Test
    void namesTheTestForEachFieldInWordsAJavaNameCanHold() {
        final List<String> three = Arrays.asList("parentId", "first-name", "tags[0].id");
        assertThat(Arrays.asList(DocumentMismatchTests.nameWithout(three),
                DocumentMismatchTests.nameWithout(Arrays.asList("parentId", "first-name", "tags[0].id", "note"))))
                .containsExactly("acceptsABodyWithoutParentIdAndFirstNameAndTags0Id",
                        "acceptsABodyWithoutParentIdAnd3OtherFields");
    }
}
