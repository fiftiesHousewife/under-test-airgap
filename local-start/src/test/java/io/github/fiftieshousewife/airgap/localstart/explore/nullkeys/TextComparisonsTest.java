package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

class TextComparisonsTest {

    private static Map<String, List<String>> compared(final String method) throws IOException {
        return compared(method, 1);
    }

    private static Map<String, List<String>> compared(final String method, final int arguments) throws IOException {
        try (InputStream in = TextComparisonsTest.class.getResourceAsStream("fixture/comparing/Comparing.class")) {
            final ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            final MethodNode found = node.methods.stream().filter(each -> each.name.equals(method)
                    && Type.getArgumentTypes(each.desc).length == arguments).findFirst()
                    .orElseThrow(IllegalArgumentException::new);
            return TextComparisons.in(node, found);
        }
    }

    @Test
    void readsTheTextsABoundParameterAndANamedValueAreComparedWith() throws IOException {
        final Map<String, List<String>> bound = compared("status");
        final Map<String, List<String>> named = compared("period");
        final Map<String, List<String>> passedOn = compared("transition", 3);

        assertAll(
                () -> assertThat(bound).containsExactly(Map.entry("command", List.of("start", "stop"))),
                () -> assertThat(named).containsExactly(Map.entry("period", List.of("daily", "weekly"))),
                () -> assertThat(passedOn).containsExactly(Map.entry("command", List.of("approve", "activate"))));
    }
}
