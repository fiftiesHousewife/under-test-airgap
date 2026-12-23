package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.Collections;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NearGatesTest {

    @Test
    @DisplayName("A gate reading a field the response names comes first, however far from the throw it was passed")
    void putsAGateOnAFieldTheResponseNamesFirst() {
        final Route r = Route.builder()
                .gates(Stream.of("itemCount", "a", "b", "c", "d").map(NearGatesTest::onField)
                        .collect(Collectors.toList()))
                .build();
        assertThat(NearGates.nearest(r, "The parameter `itemCount` must be between 1 and 3.", Collections.emptyList())
                .get(0)
                .get(0)).isEqualTo(onField("itemCount").getInHandler());
    }

    @Test
    @DisplayName("Past the last few gates, a gate in a method of the throw's frames is offered, as it led to the throw")
    void offersAGateInAMethodOfTheThrowsFrames() {
        final Passed rule = onField("rule").toBuilder()
                .method(new MethodRef("a/b/Mappings", "create", "()V"))
                .build();
        final Route r = Route.builder()
                .gates(Stream.concat(Stream.of(rule), Stream.of("a", "b", "c", "d").map(NearGatesTest::onField))
                        .collect(Collectors.toList()))
                .build();
        assertThat(NearGates.nearest(r, "Account 4 does not exist", Arrays.asList("a.b.Accounts.find:3",
                "a.b.Mappings.create:20")).get(2)).containsExactly(rule.getInHandler());
    }

    @Test
    @DisplayName("A check on each key the body sends is offered, a check on the collection built from the keys not")
    void offersACheckOnEachKey() {
        final Term key = Each.key(new Param(1));
        final Passed check = Passed.builder()
                .inHandler(new Condition("==", call("contains", new Const("supported"), key), new Const(0)))
                .build();
        final Passed collected = Passed.builder()
                .inHandler(new Condition("==", call("isEmpty", new Collected(new Made("java/util/ArrayList", 1), key),
                        null), new Const(0)))
                .build();
        assertThat(NearGates.nearest(Route.builder().gates(Arrays.asList(check, collected)).build(), "",
                Collections.emptyList()).get(1)).containsExactly(check.getInHandler());
    }

    private static CallTo call(final String name, final Term receiver, final Term argument) {
        return CallTo.builder()
                .owner("java/util/Collection")
                .name(name)
                .descriptor(argument == null ? "()Z" : "(Ljava/lang/Object;)Z")
                .receiver(receiver)
                .arguments(argument == null ? Collections.emptyList() : Collections.singletonList(argument))
                .build();
    }

    @Test
    @DisplayName("The gate just before a check on a field the response names is offered with it, as it decides it")
    void offersTheGateThatDecidesANamedFieldsCheck() {
        final Route r = Route.builder()
                .gates(Stream.of("a", "standing", "link", "b", "c", "d").map(NearGatesTest::onField)
                        .collect(Collectors.toList()))
                .build();
        assertThat(NearGates.nearest(r, "The parameter `link` is mandatory.", Collections.emptyList()).get(0))
                .containsExactly(onField("link").getInHandler(), onField("standing").getInHandler());
    }

    private static Passed onField(final String field) {
        return Passed.builder()
                .inHandler(new Condition("==", new BodyRead(new Const(field), null, "get"), new Const(1L)))
                .build();
    }
}
