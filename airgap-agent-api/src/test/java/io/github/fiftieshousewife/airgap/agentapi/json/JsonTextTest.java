package io.github.fiftieshousewife.airgap.agentapi.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;

// JSON is read into maps in the order written, lists, strings, numbers, booleans and null; anything else is refused,
// naming where.
class JsonTextTest {

    @Test
    void readsEveryKindOfValue() {
        final Map<?, ?> read = (Map<?, ?>) JsonText.parse("{\"text\": \"a\\\"b\\u00e9\\n\", "
                + "\"list\": [1, -2.5e1, true, false, null], \"empty\": {}, \"none\": []}");

        assertAll(
                () -> assertThat(new ArrayList<Object>(read.keySet()))
                        .containsExactly("text", "list", "empty", "none"),
                () -> assertThat(read.get("text")).isEqualTo("a\"b\u00e9\n"),
                () -> assertThat(read.get("list")).isEqualTo(Arrays.asList(1.0, -25.0, true, false, null)),
                () -> assertThat((Map<?, ?>) read.get("empty")).isEmpty());
    }

    @Test
    void keepsAWholeNumberAsALongWhenAsked() {
        final Object read =
                JsonText.parseKeepingWholeNumbers("[1, -20, 2.5, 1e3, 1234567890123456789, 12345678901234567890]");
        assertThat(read)
                .isEqualTo(Arrays.asList(1L, -20L, 2.5, 1000.0, 1234567890123456789L, 1.2345678901234567e19));
    }

    @Test
    void refusesWhatIsntJson() {
        assertAll(
                () -> assertThatThrownBy(() -> JsonText.parse("{\"a\": 1,}")).hasMessageContaining("character"),
                () -> assertThatThrownBy(() -> JsonText.parse("[1 2]")).hasMessageContaining("expected ,"),
                () -> assertThatThrownBy(() -> JsonText.parse("\"\\q\"")).hasMessageContaining("unknown escape"),
                () -> assertThatThrownBy(() -> JsonText.parse("{} {}")).hasMessageContaining("more after"),
                () -> assertThatThrownBy(() -> JsonText.parse("{\"a\": ")).hasMessageContaining("unexpected end"),
                () -> assertThatThrownBy(() -> JsonText.parse("{1: 2}")).hasMessageContaining("expected \""),
                () -> assertThatThrownBy(() -> JsonText.parse("\"\\u41\"")).hasMessageContaining("four hex digits"),
                () -> assertThatThrownBy(() -> JsonText.parse("\"\\u+041\"")).hasMessageContaining("four hex digits"),
                () -> assertThatThrownBy(() -> JsonText.parse("\"\\u")).hasMessageContaining("four hex digits"));
    }
}
