package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Products;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Offline;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class FoldedGatesTest {

    private static final MethodRef PRODUCTS = new MethodRef(Type.getInternalName(Products.class), "create",
            "(Ljava/lang/String;)V");

    @Test
    @DisplayName("A check on a value a fluent builder keeps in a field reads the body's field it was given")
    void readsTheBodysFieldThroughABuilder() {
        assertThat(GraphFixtures.gateBefore(PRODUCTS, "java/lang/IllegalArgumentException")
                .map(Condition::toString)).hasValueSatisfying(t -> assertThat(t).contains("body[fixedLength]")
                .doesNotContain("Check"));
    }

    @Test
    @DisplayName("A constant compared with a field the helper reads is the constant's value and the body's field")
    void readsAConstantComparedWithABodyField() {
        assertThat(GraphFixtures.gateBefore(PRODUCTS, "java/lang/IllegalStateException")
                .map(Condition::toString)).hasValueSatisfying(t -> assertThat(t).contains("advanced-allocation",
                "body[strategy]").doesNotContain("Helper"));
    }

    @Test
    @DisplayName("Both gates hold only the body, constants and library calls, so are judged with no application")
    void judgesBothGatesOffline() {
        assertThat(Stream.of("java/lang/IllegalArgumentException", "java/lang/IllegalStateException")
                .map(t -> GraphFixtures.gateBefore(PRODUCTS, t).map(FoldedGatesTest::judged)))
                .allSatisfy(t -> assertThat(t).hasValueSatisfying(x -> assertThat(x).startsWith("true")));
    }

    @Test
    @DisplayName("Each gate the route to the strategy check passes in the validator and its helper is judged offline")
    void judgesEveryGateInTheValidatorOffline() {
        assertThat(GraphFixtures.routeTo(PRODUCTS, "java/lang/IllegalStateException")
                .map(r -> r.getGates()
                        .stream()
                        .filter(FoldedGatesTest::inValidator)
                        .map(p -> judged(p.getInHandler()))
                        .collect(Collectors.toList())))
                .hasValueSatisfying(gates -> assertThat(gates).isNotEmpty()
                        .allSatisfy(x -> assertThat(x).startsWith("true")));
    }

    private static boolean inValidator(final Passed p) {
        final String owner = p.getMethod().getOwner();
        return owner.endsWith("/ProductValidator") || owner.endsWith("/JsonHelper");
    }

    private static String judged(final Condition c) {
        final Walker w = WalkFixtures.walker();
        final Predicate<String> isApplication = owner -> w.node(owner) != null;
        return Offline.decides(c, isApplication) + " " + Offline.blocking(c, isApplication)
                .map(Object::toString)
                .orElse("") + " in " + c;
    }
}
