package io.github.fiftieshousewife.airgap.localstart.answers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

// An answer is built for each type the way Jackson 3 reads it, which has dates and optionals of its own, and kept only
// if Jackson 3 reads it back as that type.
class Jackson3AnswersTest {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private static JsonNode body(final String type) {
        return MAPPER.readTree(new Jackson3Answers().answer(TypeNames.parse(type))[1]);
    }

    @Test
    void fillsEveryPropertyJackson3ReadsByItsJsonName() {
        final JsonNode rates = body(Shapes.Rates.class.getName());
        final Shapes.Rates read = MAPPER.treeToValue(rates, Shapes.Rates.class);
        assertAll(
                () -> assertThat(rates.get("base").asString()).isEqualTo("base"),
                () -> assertThat(rates.has("issued_by")).isTrue(),
                () -> assertThat(read.rates).isNotEmpty(),
                () -> assertThat(read.date).as("a date, which Jackson 3 reads itself").isNotNull(),
                () -> assertThat(read.note).isPresent());
    }

    @Test
    void buildsListsOfBeansAndCutsShortATypeThatRefersToItself() {
        final List<Shapes.Order> orders = MAPPER.readerForListOf(Shapes.Order.class)
                .readValue(body(List.class.getName() + "<" + Shapes.Order.class.getName() + ">"));
        assertAll(
                () -> assertThat(orders.get(0).getLines()).extracting(Shapes.Line::getSku).containsExactly("sku"),
                () -> assertThat(body(Shapes.Category.class.getName()).get("parent").isNull()).isTrue());
    }

    @Test
    void answersTextForTextAndNothingForWhatItCantLoad() {
        final Jackson3Answers answers = new Jackson3Answers();
        assertAll(
                () -> assertThat(answers.answer(TypeNames.parse("java.lang.String"))).containsExactly("text/plain",
                        "text"),
                () -> assertThat(answers.answer(TypeNames.parse("com.example.NoSuchClass"))).isEmpty());
    }
}
