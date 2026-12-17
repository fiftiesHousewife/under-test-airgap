package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import lombok.Value;

/**
 * Two rules for one field and keyword, ordered: the stricter, the looser, and a value only the looser takes, or null
 * where the kind can't write one.
 *
 * @param <T> the rules' type
 */
@Value
public class Order<T extends Held> {

    T stricter;
    T looser;
    String onlyLooserTakes;
}
