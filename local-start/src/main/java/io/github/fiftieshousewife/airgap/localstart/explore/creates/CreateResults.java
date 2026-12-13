package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.NotTaken;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * How each create ended, with its tries: a line for each in the console as the creates finish, and a line for each in
 * FILE, {@code explore-results.jsonl} in the loop's folder (schema/airgap-explore-results.schema.json), so the work
 * goes where most creates are blocked.
 */
public final class CreateResults {

    public static final String FILE = "explore-results.jsonl";

    private static final Map<Next.Step, String> TEXTS = new EnumMap<>(Next.Step.class);

    private final Map<String, Integer> tries = new LinkedHashMap<>();
    private final Map<String, Next> ends = new LinkedHashMap<>();

    static {
        TEXTS.put(Next.Step.MADE, "table");
        TEXTS.put(Next.Step.BLOCKED, "blocked_by");
        TEXTS.put(Next.Step.STOPPED, "failure");
        TEXTS.put(Next.Step.NEEDS_ROW, "table");
        TEXTS.put(Next.Step.SEND, "failure");
    }

    /** @param create a create that sent a try, as METHOD /path */
    public void tried(final String create) {
        tries.merge(create, 1, Integer::sum);
    }

    /**
     * @param ended how each create ended, by its key; a create run again ends again
     * @return the same ends
     */
    public Map<String, Next> ended(final Map<String, Next> ended) {
        ends.putAll(ended);
        return ended;
    }

    /**
     * @param folder the loop's folder
     * @param progress the console
     * @throws IOException if the file can't be written
     */
    public void write(final File folder, final Progress progress) throws IOException {
        ends.forEach((create, end) -> progress.row(shown(create, end)));
        TextFiles.write(new File(folder, FILE), ends.entrySet().stream()
                .map(each -> JsonWriting.of(line(each.getKey(), each.getValue())) + "\n")
                .collect(Collectors.joining()));
    }

    // "  made     POST /loans                          10 tries  loans"
    String shown(final String create, final Next end) {
        final int sent = tries.getOrDefault(create, 0);
        return String.format(Locale.ROOT, "  %-8s %-40s %3d %-5s  %s", ended(end), create, sent,
                sent == 1 ? "try" : "tries", end.getText().replaceAll("\\s+", " "));
    }

    Map<String, Object> line(final String create, final Next end) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("create", create);
        line.put("ended", ended(end));
        line.put("tries", tries.getOrDefault(create, 0));
        line.put(TEXTS.get(end.getStep()), end.getText());
        if (!end.getNotTaken().isEmpty()) {
            line.put("not_taken", end.getNotTaken().stream().map(NotTaken::getField).collect(Collectors.toList()));
        }
        return line;
    }

    private static String ended(final Next end) {
        return end.getStep().name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
