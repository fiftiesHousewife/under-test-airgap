package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph.Applying;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.Type;

class GraphTextTest {

    private static final MethodRef CREATE = new MethodRef(Type.getInternalName(Applying.class), "create",
            "(Ljava/lang/String;)V");

    @Test
    @DisplayName("A graph written as text reads back the same, with a supplement's lines joined to its method's")
    void readsBackTheGraphWrittenWithASupplement(@TempDir final Path folder) throws IOException {
        final Map<String, Set<String>> graph = GraphText.of(graph());
        final Map<String, Set<String>> extra = new TreeMap<>();
        extra.put(GraphText.name(CREATE), new TreeSet<>(Collections.singleton("99 line 1 THROW [] added by hand")));
        GraphText.write(graph, folder.resolve("graph.jsonl"));
        GraphText.write(extra, folder.resolve("supplement.jsonl"));
        final Map<String, Set<String>> read = GraphText.read(Arrays.asList(folder.resolve("graph.jsonl"),
                folder.resolve("supplement.jsonl")));
        assertAll(
                () -> assertThat(read.keySet()).isEqualTo(graph.keySet()),
                () -> assertThat(read.get(GraphText.name(CREATE))).containsAll(graph.get(GraphText.name(CREATE)))
                        .contains("99 line 1 THROW [] added by hand"),
                () -> assertThat(GraphText.differences(read, graph)).singleElement()
                        .asString()
                        .startsWith("missing in"));
    }

    @Test
    @DisplayName("Each method's graph lists its gates with their conditions and its calls with their methods")
    void listsGatesWithConditionsAndCallsWithMethods() {
        final Set<String> lines = GraphText.of(graph()).get(GraphText.name(CREATE));
        assertAll(
                () -> assertThat(lines).anyMatch(l -> l.contains("GATE") && l.contains("isEmpty")),
                () -> assertThat(lines).anyMatch(l -> l.contains("CALL") && l.contains("orThrow")),
                () -> assertThat(lines).anyMatch(l -> l.startsWith("entry ")));
    }

    private static HandlerGraph graph() {
        return GraphFixtures.graphRead(WalkFixtures.walker(), CREATE);
    }
}
