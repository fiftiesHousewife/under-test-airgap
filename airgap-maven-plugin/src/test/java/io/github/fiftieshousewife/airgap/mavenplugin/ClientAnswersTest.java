package io.github.fiftieshousewife.airgap.mavenplugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

// Nothing recorded, for an application reading its answer with each HTTP client and JSON library (RestTemplate,
// RestClient and WebClient with Jackson, RestTemplate with Gson, Feign with Gson and with Jackson 3): the first start
// reads an empty object and fails; the loop builds an answer from the class the application reads it into, the way
// its library reads it, and the next start is ready. Gson's answers are for a class Jackson can't set, so only an
// answer built for Gson starts those.
@Tag("slow")
class ClientAnswersTest {

    @ParameterizedTest
    @ValueSource(classes = {RatesApplication.class, RestClientRatesApplication.class, WebClientRatesApplication.class,
        GsonRatesApplication.class, FeignRatesApplication.class, Jackson3RatesApplication.class})
    void finishesWithAnAnswerBuiltTheWayTheApplicationsLibraryReadsIt(final Class<?> application,
            @TempDir final Path root) throws IOException, URISyntaxException {
        final TestBenchMojo goal = TestBenchRuns.goal(root, application, TestBenchRuns.RATES);

        assertAll(
                () -> assertThatCode(goal::execute).doesNotThrowAnyException(),
                () -> assertThat(new String(Files.readAllBytes(root.resolve("target/airgap/test-bench/stand-ins"
                        + "/rates.json")), StandardCharsets.UTF_8)).as("built, for a person to review")
                        .contains("\"path\": \"/api/rates\"", "\"base\":\"base\"", "\"rates\":{\"key\":1.5}"));
    }
}
