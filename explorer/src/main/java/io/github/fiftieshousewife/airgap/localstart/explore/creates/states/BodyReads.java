package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

// The rows a try read because of its body. A row read in any try whose body sent no field its value is read for
// another reason, such as the signed-in user's row an application reads on every request, so it is not the body's in
// a later try either, even where a field happens to send the same value
final class BodyReads {

    private final Set<List<String>> others = new HashSet<>();

    List<Lookup> of(final TryOutcome outcome) {
        final Collection<String> sent = outcome.getBody().values();
        outcome.getReads().stream().filter(read -> !sent.contains(read.getValue())).map(BodyReads::row)
                .forEach(others::add);
        return outcome.getReads().stream().filter(read -> !others.contains(row(read))).collect(Collectors.toList());
    }

    private static List<String> row(final Lookup read) {
        return Arrays.asList(read.getTable().toLowerCase(Locale.ROOT), read.getColumn().toLowerCase(Locale.ROOT),
                read.getValue());
    }
}
