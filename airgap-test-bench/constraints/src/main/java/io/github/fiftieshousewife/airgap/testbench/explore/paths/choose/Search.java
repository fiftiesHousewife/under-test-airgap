package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

// Where the choosing has got to: the body so far, each body tried, the paths no edit repaired since the body last
// changed, and the log
final class Search {

    private final Set<String> seen = new HashSet<>();
    private final Set<Integer> passedOver = new HashSet<>();
    private final List<String> log = new ArrayList<>();
    private Object body;

    Search(final Object body) {
        this.body = body;
        seen.add(String.valueOf(body));
    }

    Object getBody() {
        return body;
    }

    List<String> getLog() {
        return log;
    }

    boolean isSeen(final Object tried) {
        return seen.contains(String.valueOf(tried));
    }

    boolean isPassedOver(final int path) {
        return passedOver.contains(path);
    }

    void made(final Optional<Edit> repair, final int path, final Site site) {
        log.add(String.format(Locale.ROOT, "%s for %s", repair.map(Edit::getWhat).orElse("no repair"), site));
        if (repair.isPresent()) {
            body = repair.get().getBody();
            seen.add(String.valueOf(body));
            passedOver.clear();
        } else {
            passedOver.add(path);
        }
    }
}
