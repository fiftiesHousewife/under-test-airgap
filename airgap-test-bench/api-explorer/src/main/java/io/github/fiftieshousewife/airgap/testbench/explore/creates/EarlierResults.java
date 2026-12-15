package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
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

// How the run before ended each POST endpoint, read from the results file it wrote, beside this run's: how many
// succeeded then and now, from how many requests, and each whose ending changed, for the console, so a change to the
// explorer is measured by the run that follows it. A file written before the endings and requests were named as they
// are now is read with the words it holds made the same
final class EarlierResults {

    private static final String SUCCEEDED = "succeeded";
    private static final Map<String, String> ENDED_BEFORE = words("made", SUCCEEDED, "stopped", "failed", "blocked",
            "not sent");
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
                final String end = String.valueOf(read.get("ended"));
                ended.put(String.valueOf(read.get("create")), ENDED_BEFORE.getOrDefault(end, end));
                tries += ((Number) read.get(read.containsKey("requests") ? "requests" : "tries")).intValue();
            }
        }
        return new EarlierResults(ended, tries);
    }

    List<String> compared(final Map<String, String> now, final int triesNow) {
        if (endedBefore.isEmpty()) {
            return Collections.emptyList();
        }
        final List<String> rows = new ArrayList<>();
        rows.add(String.format(Locale.ROOT, "  the run before: %s; this run: %s",
                tally(endedBefore.values(), triesBefore), tally(now.values(), triesNow)));
        now.forEach((create, end) -> {
            final String before = endedBefore.get(create);
            if (before != null && !before.equals(end)) {
                rows.add(String.format(Locale.ROOT, "  %-9s -> %-9s %s", before, end, create));
            }
        });
        return rows;
    }

    // "2 of 3 POST endpoints succeeded, from 19 requests"
    private static String tally(final Collection<String> ends, final int requests) {
        return String.format(Locale.ROOT, "%d of %d POST endpoints succeeded, from %d requests",
                ends.stream().filter(SUCCEEDED::equals).count(), ends.size(), requests);
    }

    // The words an earlier run's results file may hold, before the endings were named as they are now
    private static Map<String, String> words(final String... pairs) {
        final Map<String, String> words = new LinkedHashMap<>();
        for (int at = 0; at < pairs.length; at += 2) {
            words.put(pairs[at], pairs[at + 1]);
        }
        return words;
    }
}
