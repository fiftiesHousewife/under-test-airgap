package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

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

class EntityColumnsTest {

    @Test
    @DisplayName("A column's value flows from the body's fields a call passes on, in each branch")
    void flowsFromTheFieldsACallPassesOnInEachBranch() {
        assertThat(EntityColumns.flowsFrom(new Merge(Arrays.asList(new Const(null), call("trim", field("name"))))))
                .containsExactly("name");
    }

    @Test
    @DisplayName("A field path reading couldn't follow holds none of the body's fields its receiver was made from")
    void aFieldNotFollowedFlowsFromNoField() {
        assertThat(EntityColumns.flowsFrom(new FieldRead("createdBy", call("instance", field("name"))))).isEmpty();
    }

    @Test
    @DisplayName("An object made from the body's fields is none of them")
    void anObjectMadeFromTheBodyFlowsFromNoField() {
        assertThat(EntityColumns.flowsFrom(call("<init>", field("name")))).isEmpty();
    }

    @Test
    @DisplayName("A saved row's column is kept where its value is a parameter's field, which the caller may pass the "
            + "body's value in, and left out where it is a constant")
    void keepsAParametersFieldAndLeavesOutAConstant() {
        final EntityColumns branch = new EntityColumns("example/Branch", "m_branch",
                Arrays.asList(column("name"), column("status")), Collections.emptyList());
        assertThat(branch.values(f -> "name".equals(f) ? new FieldRead(f, new Param(1)) : new Const(100)))
                .containsExactly(new Const("name"), new FieldRead("name", new Param(1)));
    }

    private static EntityColumns.Column column(final String name) {
        return EntityColumns.Column.builder()
                .field(name)
                .column(name)
                .nullable(true)
                .build();
    }

    private static Term field(final String name) {
        return new BodyRead(new Const(name), null, "get");
    }

    private static CallTo call(final String name, final Term argument) {
        return CallTo.builder()
                .owner("example/Made")
                .name(name)
                .descriptor("(Ljava/lang/Object;)Ljava/lang/Object;")
                .receiver(null)
                .arguments(Collections.singletonList(argument))
                .build();
    }
}
