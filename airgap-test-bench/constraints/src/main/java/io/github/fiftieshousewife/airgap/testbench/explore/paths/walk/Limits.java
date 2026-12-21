package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import lombok.Builder;
import lombok.Value;

/**
 * How far path reading goes before it stands one term or way for the rest, each limit reached listed in the rules
 * file. {@code ways}: the ways to an instruction listed, past which one more way, a condition nothing decides, stands
 * for the rest.
 */
@Value
@Builder(toBuilder = true)
public class Limits {

    public static final Limits DEFAULTS = Limits.builder().build();

    @Builder.Default
    int ways = 16;
}
