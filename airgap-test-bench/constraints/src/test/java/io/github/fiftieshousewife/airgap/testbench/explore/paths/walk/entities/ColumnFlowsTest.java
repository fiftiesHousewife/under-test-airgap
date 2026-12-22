package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ColumnFlowsTest {

    private static final ColumnFlows FLOWS = new ColumnFlows("example/Client"::equals);

    @Test
    @DisplayName("A column's value flows from the body's fields a call passes on, in each branch")
    void flowsFromTheFieldsACallPassesOnInEachBranch() {
        final Term value = new Merge(Arrays.asList(new Const(null), call("Text", "trim", field("name"))));
        assertThat(FLOWS.of(value)).containsExactly("name");
    }

    @Test
    @DisplayName("A field path reading couldn't follow holds none of the body's fields its receiver was made from")
    void aFieldNotFollowedFlowsFromNoField() {
        assertThat(FLOWS.of(new FieldRead("createdBy", call("Client", "instance", field("name")))))
                .isEmpty();
    }

    @Test
    @DisplayName("A value read from an object the application made from the body, as an event's type, holds none of "
            + "its fields")
    void aValueOfAnObjectTheApplicationMadeFlowsFromNoField() {
        assertThat(FLOWS.of(on(call("example/Event", "<init>", field("name")), "getType"))).isEmpty();
    }

    @Test
    @DisplayName("A value the JDK makes from a body's field, as a number, holds the field")
    void aValueTheJdkMakesHoldsTheField() {
        assertThat(FLOWS.of(call("java/math/BigDecimal", "<init>", field("amount"))))
                .containsExactly("amount");
    }

    @Test
    @DisplayName("A row the request makes with a static factory is its own, and a value read or made from it, as a "
            + "join column's or a generated account number, holds none of the body's fields it was made from")
    void aRowAStaticFactoryMakesFlowsFromNoField() {
        final CallTo client = CallTo.builder()
                .owner("example/Client")
                .name("instance")
                .descriptor("(Ljava/lang/Object;)Lexample/Client;")
                .receiver(null)
                .arguments(Collections.singletonList(field("name")))
                .build();
        assertThat(FLOWS.of(call("example/Numbers", "generate", client))).isEmpty();
    }

    @Test
    @DisplayName("A value a static factory makes that is no entity, as an enum's constant read by its name, holds the "
            + "field it is made from")
    void aValueAStaticFactoryMakesThatIsNoEntityHoldsTheField() {
        final CallTo type = CallTo.builder()
                .owner("example/AccountType")
                .name("fromName")
                .descriptor("(Ljava/lang/String;)Lexample/AccountType;")
                .receiver(null)
                .arguments(Collections.singletonList(field("loanType")))
                .build();
        assertThat(FLOWS.of(type)).containsExactly("loanType");
    }

    @Test
    @DisplayName("A join column's row looked up by the body's id is the row the field names")
    void aRowLookedUpByTheBodysIdFlowsFromTheId() {
        assertThat(FLOWS.of(on(new Param(0), "getReferenceById", field("officeId"))))
                .containsExactly("officeId");
    }

    private static Term field(final String name) {
        return new BodyRead(new Const(name), null, "get");
    }

    private static CallTo call(final String owner, final String name, final Term argument) {
        return CallTo.builder()
                .owner(owner)
                .name(name)
                .descriptor("(Ljava/lang/Object;)Ljava/lang/Object;")
                .receiver(null)
                .arguments(Collections.singletonList(argument))
                .build();
    }

    private static CallTo on(final Term receiver, final String name, final Term... arguments) {
        return CallTo.builder()
                .owner("example/Repository")
                .name(name)
                .descriptor("()Ljava/lang/Object;")
                .receiver(receiver)
                .arguments(Arrays.asList(arguments))
                .build();
    }
}
