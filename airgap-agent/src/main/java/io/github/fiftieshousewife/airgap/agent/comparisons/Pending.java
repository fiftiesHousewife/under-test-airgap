package io.github.fiftieshousewife.airgap.agent.comparisons;

import io.github.fiftieshousewife.airgap.agent.Json;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

// The comparing calls one thread is inside, each line kept from before the call until it returns with its outcome. A
// call that threw never returns: its line is written with the outcome threw once a call it was inside returns, or the
// request ends
final class Pending {

    private static final String THREW = "threw";
    private final Deque<Open> open = new ArrayDeque<>();

    void opened(final int place, final Json line) {
        open.push(new Open(place, line));
    }

    // The lines to write as the call at the place returns: each call inside it that threw, then its own; none when its
    // line wasn't kept
    List<String> returned(final int place, final String outcome) {
        if (open.stream().noneMatch(each -> each.place == place)) {
            return Collections.emptyList();
        }
        final List<String> lines = new ArrayList<>();
        Open last = open.pop();
        while (last.place != place) {
            lines.add(last.line.field("outcome", THREW).toString());
            last = open.pop();
        }
        lines.add(last.line.field("outcome", outcome).toString());
        return lines;
    }

    // The lines of every call still open as the request ends, each of which threw
    List<String> ended() {
        final List<String> lines = new ArrayList<>();
        open.forEach(each -> lines.add(each.line.field("outcome", THREW).toString()));
        open.clear();
        return lines;
    }

    private static final class Open {

        private final int place;
        private final Json line;

        Open(final int place, final Json line) {
            this.place = place;
            this.line = line;
        }
    }
}
