package io.github.fiftieshousewife.airgap.localstart.answers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// An answer is built for each type the way Jackson reads it, and kept only if Jackson reads it back as that type:
// every property by its JSON name, nested beans, lists and maps filled, a type that refers to itself cut short, text
// for a type read as text, nothing for a class that can't be loaded.
class JacksonAnswersTest {

    private static final ObjectMapper MAPPER = new ObjectMapper().findAndRegisterModules();

    private static JsonNode body(final String type) throws IOException {
        return MAPPER.readTree(JacksonAnswers.answerFor(MAPPER, type).get("body"));
    }

    @Test
    void fillsEveryPropertyJacksonReadsByItsJsonName() throws IOException {
        final JsonNode rates = body(Shapes.Rates.class.getName());
        final Shapes.Rates read = MAPPER.treeToValue(rates, Shapes.Rates.class);
        assertAll(
                () -> assertThat(rates.get("base").asText()).as("text named after its property").isEqualTo("base"),
                () -> assertThat(rates.has("issued_by")).as("by its JSON name").isTrue(),
                () -> assertThat(read.rates).isNotEmpty(),
                () -> assertThat(read.date).as("a date, through the java.time module").isNotNull(),
                () -> assertThat(read.status).isEqualTo(Shapes.Status.OPEN),
                () -> assertThat(read.note).isPresent());
    }

    @Test
    void buildsNestedBeansInListsThroughACreator() throws IOException {
        final String type = List.class.getName() + "<" + Shapes.Order.class.getName() + ">";
        final List<Shapes.Order> orders = MAPPER.readerForListOf(Shapes.Order.class).readValue(body(type));
        assertAll(
                () -> assertThat(orders).hasSize(1),
                () -> assertThat(orders.get(0).getId()).isEqualTo(1),
                () -> assertThat(orders.get(0).getLines()).extracting(Shapes.Line::getSku).containsExactly("sku"));
    }

    // A mapper without the modules for dates and optionals can't read those properties: the others are still filled.
    @Test
    void leavesOutOnlyThePropertiesTheMapperCantRead() throws IOException {
        final ObjectMapper bare = new ObjectMapper();
        final JsonNode rates = bare.readTree(JacksonAnswers.answerFor(bare, Shapes.Rates.class.getName()).get("body"));
        assertAll(
                () -> assertThat(rates.get("base").asText()).isEqualTo("base"),
                () -> assertThat(rates.get("rates").size()).isEqualTo(1),
                () -> assertThat(rates.path("note").isNull() || rates.path("note").isMissingNode())
                        .as("Optional, without its module: null or left out").isTrue());
    }

    @Test
    void cutsShortATypeThatRefersToItself() throws IOException {
        final JsonNode category = body(Shapes.Category.class.getName());
        assertAll(
                () -> assertThat(category.get("parent").isNull()).isTrue(),
                () -> assertThat(category.get("children").get(0).isNull()).isTrue());
    }

    @Test
    void answersTextForTextAndNothingForWhatItCantLoad() {
        final Map<String, String> text = JacksonAnswers.answerFor(MAPPER, "java.lang.String");
        assertAll(
                () -> assertThat(text).containsEntry("content_type", "text/plain").containsEntry("body", "text"),
                () -> assertThat(JacksonAnswers.answerFor(MAPPER, "com.example.NoSuchClass")).isNull(),
                () -> assertThat(JacksonAnswers.answerFor(MAPPER, Shapes.Rates.class.getName()))
                        .containsEntry("content_type", "application/json"));
    }

    @Test
    void writesOneLineForEachTypeItBuiltAnAnswerFor(@TempDir final Path folder) throws IOException {
        final Path types = Files.write(folder.resolve("types.txt"), Arrays.asList(Shapes.Rates.class.getName(),
                "com.example.NoSuchClass", "java.lang.String"), StandardCharsets.UTF_8);
        JacksonAnswers.main(types.toString(), folder.resolve("answers.jsonl").toString());
        assertThat(Files.readAllLines(folder.resolve("answers.jsonl"), StandardCharsets.UTF_8)).hasSize(2)
                .allMatch(line -> line.startsWith("{\"type\":"));
    }
}
