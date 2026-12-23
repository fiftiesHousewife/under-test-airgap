package io.github.fiftieshousewife.airgap.agent.comparisons;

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

    void opened(final int place, final OutcomeLine line) {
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
            lines.add(last.line.with(THREW));
            last = open.pop();
        }
        lines.add(last.line.with(outcome));
        return lines;
    }

    // The lines of every call still open as the request ends, each of which threw
    List<String> ended() {
        final List<String> lines = new ArrayList<>();
        open.forEach(each -> lines.add(each.line.with(THREW)));
        open.clear();
        return lines;
    }

    private static final class Open {

        private final int place;
        private final OutcomeLine line;

        Open(final int place, final OutcomeLine line) {
            this.place = place;
            this.line = line;
        }
    }
}
