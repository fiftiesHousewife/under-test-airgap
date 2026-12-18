package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Verdict;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExclusiveBoundsTest {

    private static Verdict meets(final String keyword, final String value) {
        return MeetsAll.verdict(Rule.builder().fieldPath("rate").keyword(keyword).values(List.of("0"))
                .source(RuleSource.MESSAGE).readAt("a").build(), RequestValues.of(Map.of("rate", value)));
    }

    @Test
    @DisplayName("A value equal to an exclusive bound breaks it; one beyond it in the right way meets it")
    void judgesExclusiveBounds() {
        assertThat(Stream.of(meets("exclusiveMinimum", "0"), meets("exclusiveMinimum", "0.5"),
                meets("exclusiveMaximum", "0"), meets("exclusiveMaximum", "-1"), meets("minimum", "0"))
                .collect(Collectors.toList()))
                .containsExactly(Verdict.BREAKS, Verdict.MEETS, Verdict.BREAKS, Verdict.MEETS, Verdict.MEETS);
    }
}
