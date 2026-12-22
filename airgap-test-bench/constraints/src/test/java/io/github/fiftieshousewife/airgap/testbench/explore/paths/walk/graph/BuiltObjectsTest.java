package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Products;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Offline;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class BuiltObjectsTest {

    private static final MethodRef SUBMIT = new MethodRef(Type.getInternalName(Products.class), "submit",
            "(Ljava/lang/String;)V");

    private static Optional<Condition> submitsGate() {
        final Walker w = WalkFixtures.walker();
        return GraphFixtures.run(w, GraphFixtures.graphRead(w, SUBMIT), c -> c)
                .first(r -> r.getEnd().getKind() == NodeKind.RETURN && SUBMIT.equals(r.getMethod()))
                .map(Route::getGates)
                .orElse(Collections.emptyList())
                .stream()
                .filter(p -> "isOwnChange".equals(p.getMethod().getName()))
                .map(Passed::getInHandler)
                .findFirst();
    }

    @Test
    @DisplayName("A getter on an object built with the body's text, reading only what a constant set, reads no request")
    void aGetterOnABuiltObjectReadsWhatItWasBuiltWith() {
        final Condition gate = submitsGate().orElseThrow(IllegalStateException::new);
        assertThat(Offline.readsRequest(gate)).as(String.valueOf(gate)).isFalse();
    }
}
