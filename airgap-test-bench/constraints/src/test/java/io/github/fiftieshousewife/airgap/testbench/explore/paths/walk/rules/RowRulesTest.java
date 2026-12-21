package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Saves;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class RowRulesTest {

    private static final List<String> SAVES = new RowRules(WalkFixtures.walker())
            .of(WalkFixtures.walker()
                    .paths(Type.getInternalName(Saves.class), "create", "(Ljava/lang/String;)Ljava/lang/Object;"))
            .stream()
            .map(r -> String.format(Locale.ROOT, "%s %s %s %s %d", r.getSite(), r.getCode(), r.getKind(),
                    r.getFields(), r.getStatus()))
            .collect(Collectors.toList());

    @Test
    @DisplayName("Each constraint the annotations declare on a column the body reaches is a rule on the body's field")
    void readsEachConstraintOnAColumnTheBodyReaches() {
        assertThat(SAVES).containsExactlyInAnyOrder(
                "m_branch.name not null REQUIRED [name] 500",
                "m_branch.name unique SIMPLE [name] 500",
                "m_branch.name at most 100 characters SIMPLE [name] 500",
                "m_branch.code at most 20 characters SIMPLE [code] 500",
                "m_branch.office_id not null REQUIRED [officeId] 500",
                "m_branch.office_id a row of m_office PREREQUISITE [officeId] 500",
                "m_branch(office_id, code) unique COMPLEX [code, officeId] 500");
    }
}
