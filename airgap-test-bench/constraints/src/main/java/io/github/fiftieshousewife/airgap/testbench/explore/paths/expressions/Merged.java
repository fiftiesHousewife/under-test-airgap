package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.Value;

/**
 * One of several values, where branches that made different values meet, in the order of the code. Each value may
 * hold the conditions under which its branch is taken, one list for each way to it; where they are held, the value is
 * the last whose conditions hold.
 */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
public class Merged implements Expression {

    List<Expression> values;
    List<List<List<Condition>>> when;

    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    boolean readingParameters = values.stream().anyMatch(Expression::readsParameters)
            || when.stream().flatMap(List::stream).flatMap(List::stream).anyMatch(Condition::readsParameters);

    /** @param values the values merged, with no conditions held */
    public Merged(final List<Expression> values) {
        this(values, Collections.emptyList());
    }

    /**
     * @param values the values merged
     * @param when each value's ways, in the same order, or none
     */
    public Merged(final List<Expression> values, final List<List<List<Condition>>> when) {
        this.values = Collections.unmodifiableList(new ArrayList<>(values));
        this.when = Collections.unmodifiableList(new ArrayList<>(when));
    }

    @Override
    public int size() {
        int size = 1 + values.stream().mapToInt(Expression::size).sum();
        for (final List<List<Condition>> ways : when) {
            for (final List<Condition> way : ways) {
                size += way.stream().mapToInt(Merged::sizeOf).sum();
            }
        }
        return size;
    }

    @Override
    public boolean readsParameters() {
        return isReadingParameters();
    }

    @Override
    public Expression substituted(final Substitution actual) {
        final List<List<List<Condition>>> replaced = new ArrayList<>();
        for (final List<List<Condition>> ways : when) {
            replaced.add(ways.stream().map(way -> Condition.with(way, actual)).collect(Collectors.toList()));
        }
        return new Merged(values.stream().map(value -> value.with(actual)).collect(Collectors.toList()), replaced);
    }

    @Override
    public String toString() {
        if (when.isEmpty()) {
            return String.format(Locale.ROOT, "one of %s", values);
        }
        final List<String> shown = new ArrayList<>();
        for (int each = 0; each < values.size(); each++) {
            shown.add(String.format(Locale.ROOT, "%s when %s", values.get(each), when.get(each)));
        }
        return String.format(Locale.ROOT, "one of %s", shown);
    }

    private static int sizeOf(final Condition condition) {
        return condition.getLeft().size() + condition.getRight().size();
    }
}
