package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Sessions.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.EachKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BodyVersionsTest {

    @Test
    @DisplayName("Each body held has one memo, found by the body itself, not by an equal one")
    void keepsOneMemoForEachBody() {
        final Solve s = Sessions.on("{\"a\":1}");
        final Object first = s.versions.version();
        final Object again = s.versions.version();
        s.body = new LinkedHashMap<>(s.body);
        assertAll(
                () -> assertThat(again).isSameAs(first),
                () -> assertThat(s.versions.version()).isNotSameAs(first));
    }

    @Test
    @DisplayName("The memo of a body is forgotten once four later bodies have been held")
    void forgetsTheOldestOfFiveBodies() {
        final Solve s = Sessions.on("{\"a\":1}");
        final Map<String, Object> first = s.body;
        final Object memo = s.versions.version();
        for (int i = 0; i < 4; i++) {
            s.body = new LinkedHashMap<>(first);
            s.versions.version();
        }
        s.body = first;
        assertThat(s.versions.version()).isNotSameAs(memo);
    }

    @Test
    @DisplayName("The body's text is written once for each body")
    void writesTheBodysText() {
        final Solve s = Sessions.on("{\"a\":1}");
        assertThat(s.versions.bodyText()).isEqualTo("{\"a\":1}");
    }

    @Test
    @DisplayName("A value is remembered by the key in its turn only when it reads each key")
    void keysOnlyValuesThatReadEachKey() {
        final Solve s = Sessions.on("{\"a\":1}");
        final Term eachKey = new EachKey(new Param(1));
        s.key = "a";
        assertAll(
                () -> assertThat(s.versions.keyed(eachKey)).isEqualTo(Arrays.asList(eachKey, "a")),
                () -> assertThat(s.versions.keyed(field("a"))).isEqualTo(field("a")));
    }
}
