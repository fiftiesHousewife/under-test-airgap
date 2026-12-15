package io.github.fiftieshousewife.airgap.localstart.secondstart;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

// The numbers of a state's row versions, as the stand-in writes them: 1-40,42; none for a table met empty
final class Ranges {

    private final List<long[]> each;

    private Ranges(final List<long[]> each) {
        this.each = each;
    }

    static Ranges of(final String ranges) {
        return new Ranges(Arrays.stream(ranges.split(",")).filter(range -> !range.isEmpty())
                .map(range -> range.split("-"))
                .map(ends -> new long[] {Long.parseLong(ends[0]), Long.parseLong(ends[ends.length - 1])})
                .collect(Collectors.toList()));
    }

    boolean hold(final long number) {
        return each.stream().anyMatch(range -> range[0] <= number && number <= range[1]);
    }
}
