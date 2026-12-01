package io.github.fiftieshousewife.airgap.localstart.answers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import java.util.List;
import org.junit.jupiter.api.Test;

// An answer is built for each type the way Gson reads it, and kept only if Gson reads it back as that type: every
// field it reads, by its serialized name, inherited ones too, but not static or transient ones; generic types with
// their arguments; a type that refers to itself cut short; a field Gson can't read left out rather than losing the
// rest; text for a type read as text, nothing for a class that can't be loaded.
class GsonAnswersTest {

    private static final Gson GSON = new Gson();

    private static String[] answer(final String type) {
        return new GsonAnswers(GSON).answer(TypeNames.parse(type));
    }

    private static JsonObject object(final String type) {
        return GSON.fromJson(answer(type)[1], JsonObject.class);
    }

    @Test
    void fillsEveryFieldGsonReadsByItsSerializedName() {
        final JsonObject json = object(GsonShapes.Rates.class.getName());
        final GsonShapes.Rates rates = GSON.fromJson(json, GsonShapes.Rates.class);
        assertAll(
                () -> assertThat(rates.getBase()).as("text named after its field").isEqualTo("base"),
                () -> assertThat(rates.getIssuedBy()).as("by its serialized name").isEqualTo("issued_by"),
                () -> assertThat(rates.getSource()).as("an inherited field").isEqualTo("source"),
                () -> assertThat(rates.getRates()).containsKey("key"),
                () -> assertThat(rates.getStatus()).isEqualTo(Shapes.Status.OPEN),
                () -> assertThat(json.keySet()).as("neither static nor transient")
                        .doesNotContain("ignoredStatic", "cached"),
                () -> assertThat(rates.getCallback()).as("an interface: only null reads").isNull());
    }

    @Test
    void fillsAGenericTypesFieldsWithItsArguments() {
        final String type = GsonShapes.Page.class.getName() + "<" + GsonShapes.Rates.class.getName() + ">";
        final GsonShapes.Page<GsonShapes.Rates> page = GSON.fromJson(answer(type)[1],
                new TypeToken<GsonShapes.Page<GsonShapes.Rates>>() { }.getType());
        assertThat(page.getItems()).singleElement().extracting(GsonShapes.Rates::getBase).isEqualTo("base");
    }

    @Test
    void buildsAListOfBeansAndCutsShortATypeThatRefersToItself() {
        final List<GsonShapes.Category> categories = GSON.fromJson(answer("java.util.List<"
                + GsonShapes.Category.class.getName() + ">")[1], new TypeToken<List<GsonShapes.Category>>() { }
                .getType());
        assertThat(categories).singleElement().extracting(GsonShapes.Category::getParent).isNull();
    }

    @Test
    void answersTextForTextAndNothingForWhatItCantLoad() {
        assertAll(
                () -> assertThat(answer("java.lang.String")).containsExactly("text/plain", "text"),
                () -> assertThat(answer("com.example.NoSuchClass")).isEmpty(),
                () -> assertThat(answer("java.util.Map<java.lang.String, java.lang.Integer>")[1])
                        .isEqualTo("{\"key\":1}"));
    }
}
