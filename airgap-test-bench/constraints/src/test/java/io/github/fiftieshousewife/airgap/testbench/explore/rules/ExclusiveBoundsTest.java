package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExclusiveBoundsTest {

    private static Optional<Boolean> meets(final String keyword, final String value) {
        return MeetsAll.judged(Rule.builder().fieldPath("rate").keyword(keyword).values(List.of("0"))
                .source(RuleSource.MESSAGE).readAt("a").build(), Map.of("rate", value));
    }

    @Test
    @DisplayName("A value equal to an exclusive bound breaks it; one beyond it in the right way meets it")
    void judgesExclusiveBounds() {
        assertThat(Stream.of(meets("exclusiveMinimum", "0"), meets("exclusiveMinimum", "0.5"),
                meets("exclusiveMaximum", "0"), meets("exclusiveMaximum", "-1"), meets("minimum", "0"))
                .map(Optional::get).collect(Collectors.toList())).containsExactly(false, true, false, true, true);
    }
}
