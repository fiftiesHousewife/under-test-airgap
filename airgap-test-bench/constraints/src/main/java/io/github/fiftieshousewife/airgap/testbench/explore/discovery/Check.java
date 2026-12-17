package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import lombok.Value;

/**
 * One condition on the way to an error site: what is compared, the comparison that holds on the side that leads to
 * the site, such as {@code <} or {@code ==}, and what it is compared with. A test of one value against zero or null
 * compares it with the constant {@code 0} or {@code null}.
 */
@Value
public class Check {

    Origin left;
    String operator;
    Origin right;

    /** @return whether either side is a parameter, a field of the object called on, or a field of the body */
    public boolean isTraced() {
        return isTraced(left) || isTraced(right);
    }

    private static boolean isTraced(final Origin value) {
        return value.getParameter() >= 0 || value.getField() != null || !value.getPath().isEmpty();
    }
}
