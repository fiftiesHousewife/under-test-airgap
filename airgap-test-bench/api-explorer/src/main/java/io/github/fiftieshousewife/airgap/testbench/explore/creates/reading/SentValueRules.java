package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// What the values a try sent showed of their fields, as rules: a field whose value the try's SQL found by a column a
// foreign key refers to refers to that table's column, from the SQL, when it is the one field that sent the value;
// and a field sent a later day than the run's, as a failure seemed to be about the run's day, takes that day at the
// least, at a message's rank
final class SentValueRules {

    private SentValueRules() {
    }

    static List<Rule> of(final TryOutcome read, final CreateTries tries, final String route) {
        final Map<String, String> body = tries.body();
        final List<Rule> rules = new ArrayList<>();
        read.getLookups().stream()
                .filter(lookup -> lookup.isReferred() && lookup.isFound())
                .forEach(lookup -> onlyHolding(body, lookup.getValue())
                        .forEach(path -> rules.add(about(path, RuleSource.SQL, route)
                                .kind(RuleKind.REFERENCES)
                                .value(referred(lookup))
                                .build())));
        tries.sources(body).forEach((path, source) -> {
            if ("later_date".equals(source)) {
                rules.add(about(path, RuleSource.MESSAGE, route).kind(RuleKind.MINIMUM).value(body.get(path)).build());
            }
        });
        return rules;
    }

    private static String referred(final Lookup lookup) {
        return String.format(Locale.ROOT, "%s.%s", lookup.getTable(), lookup.getColumn());
    }

    private static List<String> onlyHolding(final Map<String, String> body, final String value) {
        final List<String> holding = new ArrayList<>();
        body.forEach((path, sent) -> {
            if (sent != null && sent.equals(value)) {
                holding.add(path);
            }
        });
        return holding.size() == 1 ? holding : Collections.emptyList();
    }

    private static Rule.RuleBuilder about(final String path, final RuleSource evidence, final String route) {
        return Rule.builder()
                .fieldPath(path)
                .source(evidence)
                .readAt(route);
    }
}
