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

    /**
     * @return whether one side is a field of an object through calls, such as a row a repository field read, and
     *     neither a field of the body: a condition on the application's own state, which can't be read
     */
    public boolean isOfState() {
        return (isState(left) || isState(right)) && left.getPath().isEmpty() && right.getPath().isEmpty();
    }

    private static boolean isState(final Origin value) {
        return value.getField() != null && !value.getCalls().isEmpty();
    }

    private static boolean isTraced(final Origin value) {
        return value.getParameter() >= 0 || value.getField() != null || !value.getPath().isEmpty();
    }
}
