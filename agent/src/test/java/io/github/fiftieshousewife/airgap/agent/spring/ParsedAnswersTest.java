package io.github.fiftieshousewife.airgap.agent.spring;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.web.client.HttpMessageConverterExtractor;
import org.springframework.web.client.RestTemplate;

// In a start by the local-start loop, each request RestTemplate sends is noted with the type its answer is read
// into, through Spring's own extractors: the plain one, and the one for a ResponseEntity, which wraps it.
class ParsedAnswersTest {

    // A rate, as an application would read one.
    @SuppressFBWarnings(value = "UUF_UNUSED_FIELD", justification = "Only its type is used")
    static final class Rate {
        String currency;
    }

    // A converter named as Spring's Gson converter is, standing in for it where Gson isn't on the class path.
    static final class GsonStringHttpMessageConverter extends StringHttpMessageConverter {
    }

    @AfterEach
    void stopNoting(@TempDir final Path folder) {
        ParsedAnswers.open(folder.resolve("calls.jsonl"), "test");
    }

    private static List<String> noted(final Path folder) throws IOException {
        final Path file = folder.resolve("calls-parsed.jsonl");
        return Files.exists(file) ? Files.readAllLines(file, StandardCharsets.UTF_8) : Collections.emptyList();
    }

    @Test
    void notesTheTypeEachRequestsAnswerIsReadInto(@TempDir final Path folder) throws IOException {
        ParsedAnswers.open(folder.resolve("calls.jsonl"), "local-start");
        final Type rates = new ParameterizedTypeReference<List<Rate>>() { }.getType();
        final URI url = URI.create("http://127.0.0.1:1/api/rates");
        ParsedAnswers.restTemplate(url, HttpMethod.GET, null, new HttpMessageConverterExtractor<>(rates,
                Collections.singletonList(new StringHttpMessageConverter())));
        ParsedAnswers.restTemplate(url, "http://x/{y}", HttpMethod.POST, null,
                new RestTemplate().responseEntityExtractor(String.class));
        ParsedAnswers.restTemplate(url, HttpMethod.GET, null, null);
        ParsedAnswers.restTemplate((Object[]) null);

        assertThat(noted(folder)).containsExactly(
                "{\"method\":\"GET\",\"url\":\"http://127.0.0.1:1/api/rates\",\"type\":\"java.util.List<"
                        + Rate.class.getName() + ">\"}",
                "{\"method\":\"POST\",\"url\":\"http://127.0.0.1:1/api/rates\",\"type\":\"java.lang.String\"}");
    }

    // Each client's request is noted once, however often it is sent or however many decoders it passes through.
    @Test
    void notesEachClientsRequestOnce(@TempDir final Path folder) throws IOException {
        ParsedAnswers.open(folder.resolve("calls.jsonl"), "local-start");
        for (int i = 0; i < 2; i++) {
            ParsedAnswers.restClient(new ClientShapes.Client(Collections.emptyList()).new SpringSixOneSpec(),
                    String.class);
            ParsedAnswers.webClient(new ClientShapes.WebClientSpec(), String.class, "bodyToFlux");
            ParsedAnswers.feign(new ClientShapes.GsonDecoder(), new ClientShapes.FeignResponse(), Rate.class);
        }

        assertThat(noted(folder)).containsExactly(
                "{\"method\":\"GET\",\"url\":\"http://127.0.0.1:1/api/rates\",\"type\":\"java.lang.String\"}",
                "{\"method\":\"GET\",\"url\":\"http://127.0.0.1:1/api/rates\",\"type\":"
                        + "\"java.util.List<java.lang.String>\"}",
                "{\"method\":\"GET\",\"url\":\"http://127.0.0.1:1/api/rates\",\"type\":\"" + Rate.class.getName()
                        + "\",\"parser\":\"gson\"}");
    }

    // RestTemplate passes its request callback, which holds the type but no converters, before the extractor: the
    // JSON library is still that of the RestTemplate's converters.
    @Test
    void namesTheLibraryOfTheRestTemplatesConvertersPastItsCallback(@TempDir final Path folder) throws IOException {
        ParsedAnswers.open(folder.resolve("calls.jsonl"), "local-start");
        final RestTemplate gson = new RestTemplate(Collections.singletonList(new GsonStringHttpMessageConverter()));
        ParsedAnswers.restTemplate(URI.create("http://127.0.0.1:1/api/rates"), HttpMethod.GET,
                gson.acceptHeaderRequestCallback(Rate.class), gson.responseEntityExtractor(Rate.class));

        assertThat(noted(folder)).containsExactly("{\"method\":\"GET\",\"url\":\"http://127.0.0.1:1/api/rates\","
                + "\"type\":\"" + Rate.class.getName() + "\",\"parser\":\"gson\"}");
    }

    @Test
    void notesNothingOutsideALocalStart(@TempDir final Path folder) throws IOException {
        ParsedAnswers.open(folder.resolve("calls.jsonl"), "test");
        ParsedAnswers.restTemplate(URI.create("http://127.0.0.1:1/"), HttpMethod.GET, null,
                new RestTemplate().responseEntityExtractor(String.class));
        ParsedAnswers.feign(new ClientShapes.GsonDecoder(), new ClientShapes.FeignResponse(), Rate.class);

        assertThat(noted(folder)).isEmpty();
    }
}
