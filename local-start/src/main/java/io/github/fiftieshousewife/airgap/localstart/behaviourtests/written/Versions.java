package io.github.fiftieshousewife.airgap.localstart.behaviourtests.written;

import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

// The numbers of the saved versions of a table's rows that one of its states lists, as ranges after its @
final class Versions {

    private Versions() {
    }

    static Set<Long> of(final String state) {
        final String ranges = state.substring(state.indexOf('@') + 1).split("[#;]", 2)[0];
        return Arrays.stream(ranges.split(",")).filter(range -> !range.isEmpty()).map(range -> range.split("-"))
                .flatMap(ends -> LongStream.rangeClosed(Long.parseLong(ends[0]), Long.parseLong(ends[ends.length - 1]))
                        .boxed())
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
