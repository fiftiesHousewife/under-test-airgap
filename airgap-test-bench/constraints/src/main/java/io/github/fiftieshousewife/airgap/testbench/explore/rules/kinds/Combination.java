package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.util.List;
import lombok.Value;

/**
 * Rules of equal rank as one: the rule kept, whose evidence and place stand for them all, and the values it holds now.
 *
 * @param <T> the rules' type
 */
@Value
public class Combination<T extends Held> {

    T kept;
    List<String> values;
}
