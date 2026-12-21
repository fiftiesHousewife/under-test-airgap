package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ComponentsTest {

    private static final MethodRef A = ref("a");
    private static final MethodRef B = ref("b");
    private static final MethodRef C = ref("c");
    private static final MethodRef D = ref("d");

    @Test
    @DisplayName("Methods that call each other share a group, and one in no cycle has its own")
    void groupsMethodsThatCallEachOther() {
        final Map<MethodRef, List<MethodRef>> calls = new LinkedHashMap<>();
        calls.put(A, Arrays.asList(B, C));
        calls.put(B, Collections.singletonList(A));
        calls.put(C, Collections.singletonList(D));
        calls.put(D, Collections.singletonList(D));
        final Map<MethodRef, Integer> groups = Components.of(calls);
        assertThat(Arrays.asList(groups.get(A).equals(groups.get(B)), groups.get(A).equals(groups.get(C)),
                groups.get(C).equals(groups.get(D)), groups.size()))
                .containsExactly(true, false, false, 4);
    }

    @Test
    @DisplayName("A chain of calls as deep as a thread's stack is grouped without overflowing it")
    void groupsADeepChain() {
        final Map<MethodRef, List<MethodRef>> calls = new LinkedHashMap<>();
        for (int i = 0; i < 100_000; i++) {
            calls.put(ref("m" + i), Collections.singletonList(ref("m" + (i + 1))));
        }
        calls.put(ref("m100000"), Collections.singletonList(ref("m0")));
        assertThat(Components.of(calls).values()).containsOnly(Components.of(calls).get(ref("m0")));
    }

    private static MethodRef ref(final String name) {
        return new MethodRef("Owner", name, "()V");
    }
}
