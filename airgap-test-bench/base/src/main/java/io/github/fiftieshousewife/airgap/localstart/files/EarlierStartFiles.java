package io.github.fiftieshousewife.airgap.localstart.files;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * An earlier start's report and the logs beside it, {@code calls.jsonl}, {@code calls-parsed.jsonl},
 * {@code calls-h2-servers.jsonl} and {@code calls-requests.jsonl}, which each start begins without, as the agent
 * appends to the last two: an earlier start's H2 servers ended with its application, and the exceptions its requests
 * met aren't this start's. Left in place, the explorer would try every earlier server before the live one.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Files beside the loop's own report, by fixed names")
public final class EarlierStartFiles {

    private static final List<String> KINDS = Arrays.asList("parsed", "h2-servers", "requests");
    private static final String ENDING = ".jsonl";

    private EarlierStartFiles() {
    }

    /**
     * @param report the start's report, {@code calls.jsonl}
     * @throws IOException if a log can't be deleted
     */
    public static void delete(final File report) throws IOException {
        Files.deleteIfExists(report.toPath());
        for (final File log : besideOf(report)) {
            Files.deleteIfExists(log.toPath());
        }
    }

    static File[] besideOf(final File report) {
        final String name = report.getName();
        final String bare = name.endsWith(ENDING) ? name.substring(0, name.length() - ENDING.length()) : name;
        return KINDS.stream().map(kind -> new File(report.getAbsoluteFile().getParentFile(),
                String.format(Locale.ROOT, "%s-%s%s", bare, kind, ENDING))).toArray(File[]::new);
    }
}
