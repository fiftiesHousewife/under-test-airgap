package io.github.fiftieshousewife.airgap.agentapi.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A setting read from JSON is the type it should be, or its default when it isn't there; one of the wrong type, or a
// key no setting has, is refused, naming it.
class ValuesTest {

    private static final Map<?, ?> READ = (Map<?, ?>) JsonText.parse("{\"name\": \"orders\","
            + " \"ports\": [80, 443], \"hosts\": [\"a\", \"b\"], \"limits\": {\"rows\": 5}, \"wait\": 30}");

    @Test
    void readsEachTypeOrItsDefault() {
        assertAll(
                () -> assertThat(Values.text(READ, "name", "-")).isEqualTo("orders"),
                () -> assertThat(Values.text(READ, "missing", "-")).isEqualTo("-"),
                () -> assertThat(Values.numbers(READ, "ports")).containsExactly(80, 443),
                () -> assertThat(Values.texts(READ, "hosts")).containsExactly("a", "b"),
                () -> assertThat(Values.textMap(READ, "limits")).containsEntry("rows", "5.0"),
                () -> assertThat(Values.number(READ, "wait", 1)).isEqualTo(30),
                () -> assertThat(Values.number(READ, "missing", 1)).isEqualTo(1),
                () -> assertThat(Values.list(READ, "missing")).isEmpty(),
                () -> assertThat(Values.map(null, "limits")).isEmpty(),
                () -> assertThat(Values.object(READ, "the settings")).isSameAs(READ));
    }

    @Test
    void refusesTheWrongTypeAndUnknownKeys() {
        assertAll(
                () -> assertThatThrownBy(() -> Values.text(READ, "wait", "-"))
                        .hasMessage("wait should be text, not 30.0"),
                () -> assertThatThrownBy(() -> Values.numbers(READ, "hosts"))
                        .hasMessageContaining("each of hosts should be a number"),
                () -> assertThatThrownBy(() -> Values.object("x", "the settings"))
                        .hasMessage("the settings should be an object, not x"),
                () -> assertThatThrownBy(() -> Values.onlyKnown(READ, Arrays.asList("name"), "the settings"))
                        .hasMessageContaining("the settings has no setting ports"));
    }
}
