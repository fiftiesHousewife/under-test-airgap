package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// How the run before ended each create, read from the results file it wrote, beside this run's: the creates made then
// and now, with the tries each run sent, and each create whose ending changed, for the console, so a change to the
// explorer is measured by the run that follows it
final class EarlierResults {

    private static final String MADE = "made";
    private final Map<String, String> endedBefore;
    private final int triesBefore;

    private EarlierResults(final Map<String, String> ended, final int tries) {
        this.endedBefore = ended;
        this.triesBefore = tries;
    }

    static EarlierResults in(final File file) throws IOException {
        final Map<String, String> ended = new LinkedHashMap<>();
        int tries = 0;
        if (file.isFile()) {
            for (final String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                final Map<?, ?> read = (Map<?, ?>) JsonText.parse(line);
                ended.put(String.valueOf(read.get("create")), String.valueOf(read.get("ended")));
                tries += ((Number) read.get("tries")).intValue();
            }
        }
        return new EarlierResults(ended, tries);
    }

    List<String> compared(final Map<String, String> now, final int triesNow) {
        if (endedBefore.isEmpty()) {
            return Collections.emptyList();
        }
        final List<String> rows = new ArrayList<>();
        rows.add(String.format(Locale.ROOT, "  the run before: %d of %d made, in %d tries; this run: %d of %d made, "
                + "in %d tries", madeOf(endedBefore.values()), endedBefore.size(), triesBefore, madeOf(now.values()),
                now.size(), triesNow));
        now.forEach((create, end) -> {
            final String before = endedBefore.get(create);
            if (before != null && !before.equals(end)) {
                rows.add(String.format(Locale.ROOT, "  %-8s -> %-8s %s", before, end, create));
            }
        });
        return rows;
    }

    private static long madeOf(final Collection<String> ends) {
        return ends.stream().filter(MADE::equals).count();
    }
}
