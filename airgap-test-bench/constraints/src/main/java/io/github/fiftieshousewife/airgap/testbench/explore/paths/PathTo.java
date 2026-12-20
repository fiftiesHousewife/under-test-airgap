package io.github.fiftieshousewife.airgap.testbench.explore.paths;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Substitution;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import lombok.Value;

/** One way to an error site: the conditions that hold on it, nearest first, and the site. */
@Value
public class PathTo {

    List<Condition> conditions;
    Site site;

    /**
     * @param conditions the conditions that hold on the way, nearest first
     * @param site the site it leads to
     */
    public PathTo(final List<Condition> conditions, final Site site) {
        this.conditions = Collections.unmodifiableList(new ArrayList<>(conditions));
        this.site = site;
    }

    /**
     * @param actual the value each parameter of the method has where a caller calls it
     * @param before the caller's conditions on the way to the call, nearest first
     * @return this way, in the caller's terms, continued back through the caller's conditions
     */
    public PathTo from(final Substitution actual, final List<Condition> before) {
        final List<Condition> all = new ArrayList<>(Condition.with(conditions, actual));
        all.addAll(before);
        return new PathTo(all, site.with(actual));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s if %s", site, conditions);
    }
}
