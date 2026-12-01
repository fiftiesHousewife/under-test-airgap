package io.github.fiftieshousewife.airgap.localstart.answers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

// An answer is built for each type the way Jackson reads it, and kept only if Jackson reads it back as that type:
// every property by its JSON name, nested beans, lists and maps filled, a type that refers to itself cut short, text
// for a type read as text, nothing for a class that can't be loaded.
class JacksonAnswersTest {

    private static final ObjectMapper MAPPER = new ObjectMapper().findAndRegisterModules();

    private static String[] answer(final ObjectMapper mapper, final String type) {
        return new JacksonAnswers(mapper).answer(TypeNames.parse(type));
    }

    private static JsonNode body(final String type) throws IOException {
        return MAPPER.readTree(answer(MAPPER, type)[1]);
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
        final JsonNode rates = bare.readTree(answer(bare, Shapes.Rates.class.getName())[1]);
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
        assertAll(
                () -> assertThat(answer(MAPPER, "java.lang.String")).containsExactly("text/plain", "text"),
                () -> assertThat(answer(MAPPER, "com.example.NoSuchClass")).isEmpty(),
                () -> assertThat(answer(MAPPER, Shapes.Rates.class.getName())[0]).isEqualTo("application/json"));
    }
}
