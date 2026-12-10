package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import static org.assertj.core.api.Assertions.assertThat;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A field the API document lists that the application rejects, alone or beside another, gets a test of its own
// beside its operation's: the first success's body with the fields added as the explorer sent them, expected to fail
// with the application's message, tagged document-mismatch
class DocumentRejectionTestsTest {

    private static final String CREATED = "{\"method\":\"POST\",\"address\":\"/api/v1/loans\",\"values\":{},"
            + "\"given\":[],\"status\":200,\"ended_at\":\"/api/v1/loans\",\"statements\":[],"
            + "\"request\":{\"address\":\"/api/v1/loans\",\"content_type\":\"application/json\","
            + "\"body\":\"{\\\"clientId\\\":1}\"}}";

    private static String rejectionTest(final Path folder, final String rejection) throws IOException {
        Files.write(folder.resolve("explore.jsonl"), ("{\"summary\":{\"document_rejections\":"
                + "{\"POST /api/v1/loans\":[" + rejection + "]}}}\n").getBytes(StandardCharsets.UTF_8));
        return BehaviourTestsTest.written(folder, CREATED).entrySet().stream()
                .filter(each -> each.getKey().endsWith("DocumentMismatchTest.java")).map(Map.Entry::getValue)
                .findFirst().orElse("");
    }

    @Test
    void writesTheSuccessWithTheRejectedFieldExpectedToFailWithTheMessage(@TempDir final Path folder)
            throws IOException {
        assertThat(rejectionTest(folder, "{\"fields\":{\"buyDownFeeType\":\"FLAT\"},\"beside\":{},"
                + "\"message\":\"The parameter buyDownFeeType is not supported.\"}")).contains(
                "@Tag(\"document-mismatch\")", "void acceptsABodyWithBuyDownFeeType()", "\"buyDownFeeType\"",
                "\"FLAT\"", ".statusCode(200)", "@ExpectedToFail(\"the API document lists buyDownFeeType, and the"
                        + " application rejects it: The parameter buyDownFeeType is not supported.\")");
    }

    @Test
    void sendsAFieldRejectedBesideAnotherWithThatOther(@TempDir final Path folder) throws IOException {
        assertThat(rejectionTest(folder, "{\"fields\":{\"fixedLength\":\"7\"},\"beside\":"
                + "{\"fixedPrincipalPercentage\":\"5.5\"},\"message\":\"The parameter fixedLength is not"
                + " supported.\"}"))
                .contains("void acceptsABodyWithFixedLengthAndFixedPrincipalPercentage()", "\"fixedLength\"",
                        "\"fixedPrincipalPercentage\"", "rejects them together");
    }
}
