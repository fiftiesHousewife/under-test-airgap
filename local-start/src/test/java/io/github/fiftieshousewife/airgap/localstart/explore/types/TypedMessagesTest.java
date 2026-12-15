package io.github.fiftieshousewife.airgap.localstart.explore.types;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

// Each message that names a field's type or lists its values, in two wordings, gives the field a value of the type
class TypedMessagesTest {

    private static final Map<String, String> SENT = sentValues();

    @Test
    void offersAnEnumsListedValuesToTheFieldJacksonNames() {
        assertAll(
                () -> assertThat(TypedMessages.listed("JSON parse error: Cannot deserialize value of type `com.example"
                        + ".Kind` from String \"ag12xy\": not one of the values accepted for Enum class: [SAVINGS, "
                        + "LOAN]", SENT)).containsEntry("kind", Set.of("SAVINGS", "LOAN")),
                () -> assertThat(TypedMessages.listed("Cannot deserialize value of type `Kind` from String \"x\": not "
                        + "one of the values accepted for Enum class: [SAVINGS] (through reference chain: "
                        + "Order[\"kind\"])", SENT)).containsEntry("kind", Set.of("SAVINGS")));
    }

    @Test
    void offersThePlainValueOfTheTypeJacksonSpringAndGsonName() {
        assertAll(
                () -> assertThat(TypedMessages.plain("Cannot deserialize value of type `java.lang.Long` from String "
                        + "\"ag7k2q\": not a valid `java.lang.Long` value", SENT)).containsEntry("officeId",
                        "1"),
                () -> assertThat(TypedMessages.plain("Failed to convert property value of type 'java.lang.String' to "
                        + "required type 'java.util.Currency' for property 'currency'", SENT))
                        .containsEntry("currency", "USD"),
                () -> assertThat(TypedMessages.plain("Failed to convert value of type 'java.lang.String' to required "
                        + "type 'java.lang.Integer'; For input string: \"ag7k2q\"", SENT)).containsEntry("officeId",
                        "1"),
                () -> assertThat(TypedMessages.plain("java.lang.IllegalStateException: Expected BOOLEAN but was "
                        + "STRING at line 1 column 12 path $.active", SENT)).containsEntry("active", "true"));
    }

    @Test
    void offersTheJsonTypeGsonWritesInItsOwnWords() {
        assertThat(TypedMessages.plain("com.google.gson.JsonSyntaxException: Expected NUMBER but was STRING at line 1 "
                + "column 30 path $.officeId", SENT)).containsEntry("officeId", "1");
    }

    @Test
    void readsAMessageQuotedInsideAJsonBody() {
        assertThat(TypedMessages.plain("{\"error\":\"Cannot deserialize value of type `java.lang.Long` from String "
                + "\\\"ag7k2q\\\": not a valid value\"}", SENT)).containsEntry("officeId", "1");
    }

    @Test
    void offersAUuidToTheFieldSentTheValueTheJdkQuotes() {
        assertAll(
                () -> assertThat(TypedMessages.plain("java.lang.IllegalArgumentException: Invalid UUID string: ag99zz",
                        SENT)).containsEntry("reference", "00000000-0000-4000-8000-000000000001"),
                () -> assertThat(TypedMessages.plain("Invalid UUID string: nothing-sent", SENT)).isEmpty());
    }

    @Test
    void offersANestedFieldByTheValueItWasSentWhenTheMessageNamesTheOuterField() {
        final Map<String, String> sent = Map.of("rule.frequency", "P1M", "rule.frequencyType", "DAYS");
        assertThat(TypedMessages.plain("Cannot deserialize value of type `java.lang.Integer` from String \"P1M\": not "
                + "a valid `java.lang.Integer` value (through reference chain: Bucket[\"rule\"]->Bucket$Rule["
                + "\"frequency\"])", sent)).containsEntry("rule.frequency", "1");
    }

    @Test
    void readsJacksonsOlderWordings() {
        assertAll(
                () -> assertThat(TypedMessages.listed("Can not construct instance of Kind from String value "
                        + "'x': value not one of declared Enum instance names: [SAVINGS, LOAN] (through reference "
                        + "chain: Order[\"kind\"])", SENT)).containsEntry("kind", Set.of("SAVINGS", "LOAN")),
                () -> assertThat(TypedMessages.plain("Can not deserialize value of type java.lang.Long from String "
                        + "\"ag7k2q\": not a valid Long value", SENT)).containsEntry("officeId", "1"));
    }

    @Test
    void takesTheFieldTheMessageNamesWhenSeveralWereSentTheValueItQuotes() {
        final Map<String, String> sent = Map.of("officeId", "1", "kind", "1");
        assertThat(TypedMessages.listed("Cannot deserialize value of type `Kind` from String \"1\": not one of the "
                + "values accepted for Enum class: [SAVINGS] at [Source: (`INCLUDE_SOURCE` disabled); line: 1] "
                + "(through reference chain: Order[\"kind\"])", sent)).containsOnlyKeys("kind");
    }

    @Test
    void readsOrgJsonsOlderAndNewerWordings() {
        assertAll(
                () -> assertThat(TypedMessages.plain("org.json.JSONException: JSONObject[\"officeId\"] is not a "
                        + "number.", SENT)).containsEntry("officeId", "1"),
                () -> assertThat(TypedMessages.plain("{\"message\":\"JSONObject[\\\"active\\\"] is not a Boolean "
                        + "(class java.lang.String : ag5t6u).\"}", SENT)).containsEntry("active", "true"));
    }

    @Test
    void readsAUuidMessageInsideAJsonBody() {
        assertThat(TypedMessages.plain("{\"message\":\"Invalid UUID string: ag99zz\"}", SENT))
                .containsEntry("reference", "00000000-0000-4000-8000-000000000001");
    }

    private static Map<String, String> sentValues() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("kind", "ag12xy");
        sent.put("officeId", "ag7k2q");
        sent.put("currency", "ag3m4n");
        sent.put("reference", "ag99zz");
        sent.put("active", "ag5t6u");
        return sent;
    }
}
