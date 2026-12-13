package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A server error the application caused gets a test of its own, beside its subject's: the request sent again,
// expecting a 4xx, expected to fail with the exception and its cause, tagged server-error; one a stand-in caused, none
class ServerErrorTestsTest {

    private static final String SEARCH = "{\"method\":\"POST\",\"address\":\"/api/v1/search\",\"values\":{},"
            + "\"given\":[],\"status\":500,\"ended_at\":\"/api/v1/search\",\"statements\":[],"
            + "\"reason\":\"%s\",\"request\":{\"address\":\"/api/v1/search\",\"content_type\":\"application/json\","
            + "\"body\":\"{\\\"query\\\":\\\"loans\\\"}\"}}";

    private static String serverErrorTest(final Map<String, String> sources) {
        return sources.entrySet().stream().filter(each -> each.getKey().endsWith("ServerErrorTest.java"))
                .map(Map.Entry::getValue).findFirst().orElse("");
    }

    @Test
    void writesTheRequestExpectingA4xxExpectedToFailWithTheException(@TempDir final Path folder)
            throws IOException {
        final Map<String, String> sources = BehaviourTestsTest.written(folder, String.format(Locale.ROOT, SEARCH,
                "java.lang.ArithmeticException: / by zero at org.example.Reports.percent:42 (the application's own"
                        + " fault)"));
        assertThat(serverErrorTest(sources)).contains("@Tag(\"server-error\")",
                "@ExpectedToFail(\"the application responds with a server error, java.lang.ArithmeticException: / by"
                        + " zero at org.example.Reports.percent:42 (the application's own fault), where it should"
                        + " respond with a 4xx\")",
                ".statusCode(Matchers.allOf(Matchers.greaterThanOrEqualTo(400), Matchers.lessThan(500)))",
                "\"loans\"", "RespondsWithAClientError()");
    }

    @Test
    void writesNoTestForAServerErrorAStandInCaused(@TempDir final Path folder) throws IOException {
        assertThat(serverErrorTest(BehaviourTestsTest.written(folder, String.format(Locale.ROOT, SEARCH,
                "JdbcSQLSyntaxErrorException: Syntax error (a statement H2 rejected)")))).isEmpty();
    }

    @Test
    void writesNoTestForAServerErrorThatReadRowsTheExplorerMadeWithSql(@TempDir final Path folder) throws IOException {
        assertThat(serverErrorTest(BehaviourTestsTest.written(folder, String.format(Locale.ROOT, SEARCH,
                "java.lang.ArithmeticException: / by zero (the application's own fault); it read m_loan, where the"
                        + " explorer made rows with SQL")))).isEmpty();
    }
}
