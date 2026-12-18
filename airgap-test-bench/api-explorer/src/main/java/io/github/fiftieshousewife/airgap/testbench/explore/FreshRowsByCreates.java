package io.github.fiftieshousewife.airgap.testbench.explore;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.parents.LastMade;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.parents.ParentRows;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Route;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Builder;

// A row made afresh, once, for each route that updates or deletes one, by the create of its collection: the create's
// 2xx request sent again, else the create run again; the route's path field and its parents' given that row's values
@Builder
final class FreshRowsByCreates {

    private static final Pattern CHANGES_ONE = Pattern.compile("(?:PUT|PATCH|DELETE) (/.*)/\\{([^}/]+)}");
    private final LastMade last;
    private final ParentRows parents;
    private final CreatesRun.Sender resend;
    private final RunAgain again;
    private final BiFunction<String, String, Optional<String>> newest;
    private final Map<String, Map<String, String>> fresh = new HashMap<>();

    // Runs a create again from its first try
    @FunctionalInterface
    interface RunAgain {

        // Whether the create made a row
        boolean succeeded(String create) throws IOException;
    }

    Map<String, String> rowFor(final Route route) throws IOException {
        final Matcher one = CHANGES_ONE.matcher(route.getOperation() == null ? "" : route.getOperation().key());
        if (one.matches() && !fresh.containsKey(route.key())) {
            final String create = "POST " + one.group(1);
            fresh.put(route.key(), last.rowOf(create, one.group(2), madeBy(create, one.group(2))));
        }
        return fresh.getOrDefault(route.key(), Collections.emptyMap());
    }

    private Optional<String> madeBy(final String create, final String field) throws IOException {
        final Optional<Map.Entry<Map<String, String>, Sent>> request = last.request(create);
        final boolean madeAgain = request.isPresent() && resend.send(create, request.get().getKey(),
                request.get().getValue()).getStatus() / 100 == 2 || again.succeeded(create);
        return madeAgain ? parents.tableOf(create).flatMap(table -> newest.apply(table, field)) : Optional.empty();
    }
}
