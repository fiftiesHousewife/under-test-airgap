package io.github.fiftieshousewife.airgap.testbench.files;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * An earlier start's report and the logs beside it, {@code calls.jsonl}, {@code calls-parsed.jsonl},
 * {@code calls-h2-servers.jsonl}, {@code calls-requests.jsonl}, {@code calls-comparison-places.jsonl} and the folder
 * {@code calls-comparisons}, which each start begins without, as the agent appends to them: an earlier start's H2
 * servers ended with its application, the exceptions and comparisons its requests met aren't this start's, and its
 * table numbers each place as this start's doesn't. Left in place, the explorer would try every earlier server before
 * the live one.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Files beside the loop's own report, by fixed names")
public final class EarlierStartFiles {

    private static final List<String> KINDS = Arrays.asList("parsed", "h2-servers", "requests", "comparison-places");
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
        final File requests = new File(report.getAbsoluteFile().getParentFile(),
                String.format(Locale.ROOT, "%s-comparisons", bare(report.getName())));
        final File[] files = requests.listFiles();
        for (final File file : files == null ? new File[0] : files) {
            Files.deleteIfExists(file.toPath());
        }
        Files.deleteIfExists(requests.toPath());
    }

    private static String bare(final String name) {
        return name.endsWith(ENDING) ? name.substring(0, name.length() - ENDING.length()) : name;
    }

    static File[] besideOf(final File report) {
        final String bare = bare(report.getName());
        return KINDS.stream().map(kind -> new File(report.getAbsoluteFile().getParentFile(),
                String.format(Locale.ROOT, "%s-%s%s", bare, kind, ENDING))).toArray(File[]::new);
    }
}
