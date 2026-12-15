package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.util.Collection;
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
    private final Set<String> expected = new HashSet<>();
    private String shared;
    private int pass = 1;

    /** @param create a create that sent a try, as METHOD /path; not counted once it has ended */
    public void tried(final String create) {
        if (!isMade(create) || afterLogin.contains(create)) {
            tries.merge(create, 1, Integer::sum);
        }
    }

    /**
     * @param ended how each create ended, by its key, each shown in the console; a create run again, to make a fresh
     *     row, keeps its first end, unless it runs again after a login or failed and now succeeds
     * @param progress the console
     * @return the same ends
     */
    public Map<String, Next> ended(final Map<String, Next> ended, final Progress progress) {
        if (shared == null) {
            shared = SharedStart.of(ended.keySet());
        }
        ended.entrySet().stream().filter(each -> afterLogin.remove(each.getKey()) || replaces(each.getKey(),
                each.getValue())).forEach(each -> {
            progress.row(shown(each.getKey(), each.getValue()));
            ends.put(each.getKey(), each.getValue());
        });
        final Map<String, Next> counted = counted();
        progress.bar("creates", Math.min(1, (double) counted.size() / Math.max(1, expected.size())), tally(counted));
        return ended;
    }

    private boolean replaces(final String create, final Next end) {
        return !ends.containsKey(create) || end.getStep() == Next.Step.MADE && !isMade(create);
    }

    private boolean isMade(final String create) {
        return ends.containsKey(create) && ends.get(create).getStep() == Next.Step.MADE;
    }

    /**
     * @param progress the console
     * @return takes the creates run again after a login, which end as they end then, their first ends counted till
     *     then, and shows the login
     */
    public Consumer<List<String>> again(final Progress progress) {
        return creates -> {
            afterLogin.addAll(creates);
            pass++;
            progress.row(String.format(Locale.ROOT, "  pass %d: logged in with a token from a code the application sent"
                    + " out; the %d POST endpoints denied or not sent run again", pass, creates.size()));
        };
    }

    /**
     * @param operations the API document's operations: the bar counts its creates alone, so a create run only to make
     *     a fresh row for a route, a POST to a path that ends in a parameter, is shown but not counted
     */
    public void expecting(final Collection<Operation> operations) {
        operations.stream().filter(CreatesByDepth::isCreate).map(Operation::key).forEach(expected::add);
    }

    // The ends the bar counts: those of the creates expected, or every end if none were
    private Map<String, Next> counted() {
        final Map<String, Next> counted = new LinkedHashMap<>(ends);
        counted.keySet().removeIf(create -> !expected.isEmpty() && !expected.contains(create));
        return counted;
    }

    // "pass 1: 12 of 254 POST endpoints ended: 8 succeeded (7 creates), 3 failed, 1 not sent"
    private String tally(final Map<String, Next> counted) {
        final Map<String, Long> by = counted.values().stream()
                .collect(Collectors.groupingBy(ResultLine::ended, LinkedHashMap::new, Collectors.counting()));
        return String.format(Locale.ROOT, "pass %d: %d of %d POST endpoints ended: %s", pass, counted.size(),
                expected.size(), by.entrySet().stream().map(each -> each.getValue() + " " + each.getKey()
                        + creates(each.getKey(), counted.values())).collect(Collectors.joining(", ")));
    }

    // " (7 creates)" after the count that succeeded: those whose 2xx inserted a row
    private static String creates(final String ended, final Collection<Next> ends) {
        final long creates = ends.stream()
                .filter(end -> end.getStep() == Next.Step.MADE && !ResultLine.text(end).isEmpty()).count();
        return "succeeded".equals(ended) ? String.format(Locale.ROOT, " (%d %s)", creates,
                creates == 1 ? "create" : "creates") : "";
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

    // "  succeeded POST /loans                         10 requests  loans", the start every address shares left out,
    // and a failure cut short
    String shown(final String create, final Next end) {
        final int sent = tries.getOrDefault(create, 0);
        final String text = end.getStep() == Next.Step.MADE && ResultLine.text(end).isEmpty() ? NO_TABLE
                : SPACES.matcher(ResultLine.text(end)).replaceAll(" ");
        return String.format(Locale.ROOT, "  %-9s %-48s %3d %-8s  %s", ResultLine.ended(end),
                SharedStart.without(create, shared), sent, sent == 1 ? "request" : "requests",
                text.length() > LONGEST_SHOWN ? text.substring(0, LONGEST_SHOWN) + "..." : text);
    }
}
