package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EntityColumnsTest {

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
}
