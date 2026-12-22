package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.call;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.Arrays;
import java.util.function.Predicate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReceiversTest {

    private static final Term OWN_FIELD = new FieldRead("limit", new Param(0));
    private static final Predicate<String> APPLICATION = ignoredOwner -> true;
    private static final Predicate<String> LIBRARY = ignoredOwner -> false;

    @Test
    @DisplayName("A term on the receiver only holds constants and what the handler's own object holds")
    void findsTermsOnTheReceiverOnly() {
        assertAll(
                () -> assertThat(Receivers.onReceiverOnly(OWN_FIELD)).isTrue(),
                () -> assertThat(Receivers.onReceiverOnly(new FieldRead("max", OWN_FIELD))).isTrue(),
                () -> assertThat(Receivers.onReceiverOnly(new Operation("+", OWN_FIELD, new Const(1L)))).isTrue(),
                () -> assertThat(Receivers.onReceiverOnly(new Merge(Arrays.asList(OWN_FIELD, new Const(1L)))))
                        .isTrue(),
                () -> assertThat(Receivers.onReceiverOnly(new Merge(Arrays.asList(new Const(2L), new Const(1L)))))
                        .isFalse(),
                () -> assertThat(Receivers.onReceiverOnly(new FieldRead("x", new Param(1)))).isFalse(),
                () -> assertThat(Receivers.onReceiverOnly(null)).isFalse());
    }

    @Test
    @DisplayName("A term reads a parameter through its receiver, its arguments or its parts")
    void findsTermsOnParameters() {
        assertAll(
                () -> assertThat(Receivers.onParameters(new Param(2), 0)).isTrue(),
                () -> assertThat(Receivers.onParameters(call(new Const("a"), new Param(1)), 0)).isTrue(),
                () -> assertThat(Receivers.onParameters(new Operation("-", new Const(1L), new FieldRead("f",
                        new Param(1))), 0)).isTrue(),
                () -> assertThat(Receivers.onParameters(call(new Const("a"), field("x")), 0)).isFalse(),
                () -> assertThat(Receivers.onParameters(new Param(2), 13)).isFalse());
    }

    @Test
    @DisplayName("A callee's result is worth lifting when it reads the body, the receiver or a parameter")
    void findsResultsWorthLifting() {
        assertAll(
                () -> assertThat(Receivers.worthLifting(field("a"), APPLICATION)).isTrue(),
                () -> assertThat(Receivers.worthLifting(OWN_FIELD, APPLICATION)).isTrue(),
                () -> assertThat(Receivers.worthLifting(new Param(1), APPLICATION)).isTrue(),
                () -> assertThat(Receivers.worthLifting(new FirstItem(new Unknown("x")), APPLICATION)).isTrue(),
                () -> assertThat(Receivers.worthLifting(call(null), APPLICATION)).isFalse());
    }

    @Test
    @DisplayName("A callee's result computed from its parameters by a library's call is worth lifting, by its own not")
    void liftsALibraryCallOnParameters() {
        assertAll(
                () -> assertThat(Receivers.worthLifting(call(null, new Param(1)), LIBRARY)).isTrue(),
                () -> assertThat(Receivers.worthLifting(call(null, new Param(1)), APPLICATION)).isFalse(),
                () -> assertThat(Receivers.worthLifting(call(null, new Unknown("x")), LIBRARY)).isFalse());
    }
}
