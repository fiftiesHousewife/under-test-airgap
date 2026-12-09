package io.github.fiftieshousewife.airgap.localstart.behaviourtests.code;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

// A JSON body is written field by field only where the calls send it byte for byte as the explorer did
class JsonCodeTest {

    private static final ClassName JSON = ClassName.get("org.example.behaviours", "Json");
    private static final Pattern NEW_LINE = Pattern.compile("\n *");

    private static String code(final String body) {
        return JsonCode.of(body, JSON).map(CodeBlock::toString).orElse("as sent");
    }

    private static String oneLine(final String written) {
        return NEW_LINE.matcher(written).replaceAll(" ");
    }

    @Test
    void writesEachFieldInOrderWithEachValueAsSent() {
        assertThat(oneLine(code("{\"name\":\"Ann \\\"A\\\"\",\"id\":12345678901,\"count\":3,\"price\":1.50,"
                + "\"tags\":[\"a\",{\"x\":null}],\"open\":true,\"shop\":{given.shop},\"on\":\"{today+1}T10:00\"}")))
                .isEqualTo("org.example.behaviours.Json.json("
                        + " org.example.behaviours.Json.field(\"name\", \"Ann \\\"A\\\"\"),"
                        + " org.example.behaviours.Json.field(\"id\", 12345678901L),"
                        + " org.example.behaviours.Json.field(\"count\", 3),"
                        + " org.example.behaviours.Json.field(\"price\","
                        + " org.example.behaviours.Json.unquoted(\"1.50\")),"
                        + " org.example.behaviours.Json.field(\"tags\", org.example.behaviours.Json.array(\"a\","
                        + " org.example.behaviours.Json.object( org.example.behaviours.Json.field(\"x\", null)))),"
                        + " org.example.behaviours.Json.field(\"open\", true),"
                        + " org.example.behaviours.Json.field(\"shop\", org.example.behaviours.Json.unquoted("
                        + "givenValue(\"shop\"))),"
                        + " org.example.behaviours.Json.field(\"on\", today(1) + \"T10:00\"))");
    }

    @Test
    void keepsTheTextAsSentWhereTheCallsWouldWriteItOtherwise() {
        assertAll(
                () -> assertThat(code("{\"name\": \"Ann\"}")).isEqualTo("as sent"),
                () -> assertThat(code("{\"a\":1,\"a\":2}")).isEqualTo("as sent"),
                () -> assertThat(code("{\"path\":\"a\\/b\"}")).isEqualTo("as sent"),
                () -> assertThat(code("[1,2]")).isEqualTo("as sent"),
                () -> assertThat(code("{\"a\":1")).isEqualTo("as sent"),
                () -> assertThat(code("{\"a\":nope}")).isEqualTo("as sent"),
                () -> assertThat(JsonCode.of("{}", JSON)).isEqualTo(Optional.of(CodeBlock.of(
                        "$T.json($>$>\n$L$<$<)", JSON, CodeBlock.of("")))));
    }

    @Test
    void escapesAQuoteABackslashAndEachControl() {
        assertThat(JsonCode.quoted("a\"b\\c\nd\u0001")).isEqualTo("\"a\\\"b\\\\c\\nd\\u0001\"");
    }
}
