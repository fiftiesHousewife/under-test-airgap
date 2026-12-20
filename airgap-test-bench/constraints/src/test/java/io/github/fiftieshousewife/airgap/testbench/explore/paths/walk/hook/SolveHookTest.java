package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SolveHookTest {

    @Test
    @DisplayName("Each argument is kept by its slot in the handler's frame, a long or double taking two")
    void keepsEachArgumentByItsSlot() {
        final Map<Integer, Object> expected = new HashMap<>();
        expected.put(1, 1L);
        expected.put(3, "a");
        expected.put(4, 2.0);
        expected.put(6, "b");
        assertThat(SolveHook.slots("(J[[Ljava/lang/String;D[I)V", new Object[] {1L, "a", 2.0, "b"}))
                .isEqualTo(expected);
    }

    @Test
    @DisplayName("A setting is read from the solve marker in the body")
    void readsASettingFromTheMarker() {
        assertThat(SolveHook.markerValue(new Object[] {3, "{\"__airgapSolve\": {\"db\": \"jdbc:h2:mem:x\"}}"}, "db"))
                .isEqualTo("jdbc:h2:mem:x");
    }

    @Test
    @DisplayName("A setting a body without the marker holds is not read")
    void readsNoSettingWithoutTheMarker() {
        assertThat(SolveHook.markerValue(new Object[] {"{\"db\": \"jdbc:h2:mem:x\"}"}, "db")).isNull();
    }

    @Test
    @DisplayName("A report is quoted as a JSON text")
    void quotesAReport() {
        assertThat(SolveHook.quoted("a\"b\\\n")).isEqualTo("\"a\\\"b\\\\\\u000a\"");
    }
}
