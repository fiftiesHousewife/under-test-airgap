package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.FailureMessage;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.NotTaken;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private static final Map<Next.Step, String> TEXTS = new EnumMap<>(Next.Step.class);

    private static final int LONGEST_SHOWN = 100;
    private static final String NO_TABLE = "in no table its SQL shows, so no create under it can run";

    private final Map<String, Integer> tries = new LinkedHashMap<>();
    private final Map<String, Next> ends = new LinkedHashMap<>();
    private String shared;
    private int expected;

    static {
        TEXTS.put(Next.Step.MADE, "table");
        TEXTS.put(Next.Step.BLOCKED, "blocked_by");
        TEXTS.put(Next.Step.STOPPED, "failure");
        TEXTS.put(Next.Step.NEEDS_ROW, "table");
        TEXTS.put(Next.Step.SEND, "failure");
    }

    /** @param create a create that sent a try, as METHOD /path; not counted once it has ended */
    public void tried(final String create) {
        if (!ends.containsKey(create)) {
            tries.merge(create, 1, Integer::sum);
        }
    }

    /**
     * @param ended how each create ended, by its key, each shown in the console; a create run again, to make a fresh
     *     row, keeps its first end
     * @param progress the console
     * @return the same ends
     */
    public Map<String, Next> ended(final Map<String, Next> ended, final Progress progress) {
        if (shared == null) {
            shared = SharedStart.of(ended.keySet());
        }
        ended.entrySet().stream().filter(each -> !ends.containsKey(each.getKey())).forEach(each -> {
            progress.row(shown(each.getKey(), each.getValue()));
            ends.put(each.getKey(), each.getValue());
        });
        progress.bar("creates", Math.min(1, (double) ends.size() / Math.max(1, expected)), counted());
        return ended;
    }

    /** @param creates how many creates the API document has, for the console's bar */
    public void expecting(final int creates) {
        expected = creates;
    }

    // "12 of 254: 8 made, 3 stopped, 1 blocked"
    private String counted() {
        final Map<String, Long> by = ends.values().stream()
                .collect(Collectors.groupingBy(CreateResults::ended, LinkedHashMap::new, Collectors.counting()));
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
                .map(each -> JsonWriting.of(line(each.getKey(), each.getValue())) + "\n")
                .collect(Collectors.joining()));
        final Map<String, String> now = new LinkedHashMap<>();
        ends.forEach((create, end) -> now.put(create, ended(end)));
        return earlier.compared(now, ends.keySet().stream().mapToInt(create -> tries.getOrDefault(create, 0)).sum());
    }

    // "  made     POST /loans                          10 tries  loans", the start every create's address shares left
    // out, and a failure cut short
    String shown(final String create, final Next end) {
        final int sent = tries.getOrDefault(create, 0);
        final String text = end.getStep() == Next.Step.MADE && textOf(end).isEmpty() ? NO_TABLE
                : SPACES.matcher(textOf(end)).replaceAll(" ");
        return String.format(Locale.ROOT, "  %-8s %-48s %3d %-5s  %s", ended(end), SharedStart.without(create, shared),
                sent, sent == 1 ? "try" : "tries",
                text.length() > LONGEST_SHOWN ? text.substring(0, LONGEST_SHOWN) + "..." : text);
    }

    private static String textOf(final Next end) {
        return end.getText() == null ? "" : FailureMessage.of(end.getText());
    }

    Map<String, Object> line(final String create, final Next end) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("create", create);
        line.put("ended", ended(end));
        line.put("tries", tries.getOrDefault(create, 0));
        line.put(TEXTS.get(end.getStep()), textOf(end));
        if (!end.getNotTaken().isEmpty()) {
            line.put("not_taken", end.getNotTaken().stream().map(NotTaken::getField).collect(Collectors.toList()));
        }
        if (end.getRequiredOnly() != 0) {
            line.put("required_only", end.getRequiredOnly());
        }
        if (!end.getUnreadMandatory().isEmpty()) {
            line.put("unread_mandatory", end.getUnreadMandatory());
        }
        return line;
    }

    private static String ended(final Next end) {
        return end.getStep().name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
