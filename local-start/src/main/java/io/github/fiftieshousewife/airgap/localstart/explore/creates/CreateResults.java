package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * How each create ended, with its tries: a line for each in the console as the creates finish, and a line for each in
 * FILE, {@code explore-results.jsonl} in the loop's folder (schema/airgap-explore-results.schema.json), so the work
 * goes where most creates are blocked.
 */
public final class CreateResults {

    public static final String FILE = "explore-results.jsonl";

    private static final Pattern SPACES = Pattern.compile("\\s+");

    private static final int LONGEST_SHOWN = 100;
    private static final String NO_TABLE = "in no table its SQL shows, so no create under it can run";

    private final Map<String, Integer> tries = new LinkedHashMap<>();
    private final Map<String, Next> ends = new LinkedHashMap<>();
    private final Set<String> afterLogin = new HashSet<>();
    private String shared;
    private int expected;

    /** @param create a create that sent a try, as METHOD /path; not counted once it has ended */
    public void tried(final String create) {
        if (!ends.containsKey(create) || afterLogin.contains(create)) {
            tries.merge(create, 1, Integer::sum);
        }
    }

    /**
     * @param ended how each create ended, by its key, each shown in the console; a create run again, to make a fresh
     *     row, keeps its first end, unless it runs again after a login
     * @param progress the console
     * @return the same ends
     */
    public Map<String, Next> ended(final Map<String, Next> ended, final Progress progress) {
        if (shared == null) {
            shared = SharedStart.of(ended.keySet());
        }
        ended.entrySet().stream().filter(each -> afterLogin.remove(each.getKey()) || !ends.containsKey(each.getKey()))
                .forEach(each -> {
            progress.row(shown(each.getKey(), each.getValue()));
            ends.put(each.getKey(), each.getValue());
        });
        progress.bar("creates", Math.min(1, (double) ends.size() / Math.max(1, expected)), counted());
        return ended;
    }

    /**
     * @param progress the console
     * @return takes the creates run again after a login, which end as they end then, their first ends counted till
     *     then, and shows the login
     */
    public Consumer<List<String>> again(final Progress progress) {
        return creates -> {
            afterLogin.addAll(creates);
            progress.row(String.format(Locale.ROOT, "  logged in with a token from a code the application sent out: %d"
                    + " creates denied or blocked run again", creates.size()));
        };
    }

    /** @param creates how many creates the API document has, for the console's bar */
    public void expecting(final int creates) {
        expected = creates;
    }

    // "12 of 254: 8 made, 3 stopped, 1 blocked"
    private String counted() {
        final Map<String, Long> by = ends.values().stream()
                .collect(Collectors.groupingBy(ResultLine::ended, LinkedHashMap::new, Collectors.counting()));
        return String.format(Locale.ROOT, "%d of %d: %s", ends.size(), expected, by.entrySet().stream()
                .map(each -> each.getValue() + " " + each.getKey()).collect(Collectors.joining(", ")));
    }

    /**
     * @param folder the loop's folder
     * @return the rows comparing this run's creates with the run before's, from the file it wrote; none if none did
     * @throws IOException if the file can't be read or written
     */
    public List<String> write(final File folder) throws IOException {
        final File file = new File(folder, FILE);
        final EarlierResults earlier = EarlierResults.in(file);
        TextFiles.write(file, ends.entrySet().stream()
                .map(each -> JsonWriting.of(ResultLine.of(each.getKey(), each.getValue(),
                        tries.getOrDefault(each.getKey(), 0))) + "\n")
                .collect(Collectors.joining()));
        final Map<String, String> now = new LinkedHashMap<>();
        ends.forEach((create, end) -> now.put(create, ResultLine.ended(end)));
        return earlier.compared(now, ends.keySet().stream().mapToInt(create -> tries.getOrDefault(create, 0)).sum());
    }

    // "  made     POST /loans                          10 tries  loans", the start every create's address shares left
    // out, and a failure cut short
    String shown(final String create, final Next end) {
        final int sent = tries.getOrDefault(create, 0);
        final String text = end.getStep() == Next.Step.MADE && ResultLine.text(end).isEmpty() ? NO_TABLE
                : SPACES.matcher(ResultLine.text(end)).replaceAll(" ");
        return String.format(Locale.ROOT, "  %-8s %-48s %3d %-5s  %s", ResultLine.ended(end),
                SharedStart.without(create, shared),
                sent, sent == 1 ? "try" : "tries",
                text.length() > LONGEST_SHOWN ? text.substring(0, LONGEST_SHOWN) + "..." : text);
    }
}
