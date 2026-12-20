package io.github.fiftieshousewife.airgap.testbench.explore.paths;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Substitution;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.EqualsAndHashCode;
import lombok.Value;

/** One way to an error site: the conditions that hold on it, nearest first, and the site. */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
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
     * @return this way, in the caller's terms, continued back through the caller's conditions; each side of a
     *     condition and each value of the site kept to {@value Pruned#MOST_SIZE} parts
     */
    public PathTo from(final Substitution actual, final List<Condition> before) {
        final List<Condition> all = Condition.with(conditions, actual).stream()
                .map(condition -> new Condition(condition.getOperator(), Pruned.bounded(condition.getLeft()),
                        Pruned.bounded(condition.getRight())))
                .collect(Collectors.toList());
        all.addAll(before);
        final Site lifted = site.with(actual);
        return new PathTo(all, lifted.toBuilder()
                .failure(Pruned.bounded(lifted.getFailure()))
                .arguments(lifted.getArguments().stream().map(Pruned::bounded).collect(Collectors.toList()))
                .build());
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s if %s", site, conditions);
    }
}
