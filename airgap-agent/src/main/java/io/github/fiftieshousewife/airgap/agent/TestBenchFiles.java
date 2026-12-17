package io.github.fiftieshousewife.airgap.agent;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * The files the agent keeps beside its report only in a start by the test bench, for the loop to read: each
 * named {@code <report>-<kind>.jsonl}.
 */
public final class TestBenchFiles {

    private static final String REPORT_ENDING = ".jsonl";
    private static final Object WRITING = new Object();

    private TestBenchFiles() {
    }

    /**
     * @param report the agent's report
     * @param run the kind of JVM
     * @param kind what the file holds, such as {@code routes}
     * @return the file beside the report, or null outside a test bench run
     */
    public static File beside(final Path report, final String run, final String kind) {
        final Path name = report.getFileName();
        if (!Settings.TEST_BENCH.equals(run) || name == null) {
            return null;
        }
        final String text = name.toString();
        final String bare = text.endsWith(REPORT_ENDING)
                ? text.substring(0, text.length() - REPORT_ENDING.length()) : text;
        return report.resolveSibling(bare + "-" + kind + REPORT_ENDING).toFile();
    }

    /**
     * @param into one of these files
     * @param line a JSON line, written whole at its end, one writer at a time
     * @throws IOException if it can't be written
     */
    public static void append(final File into, final String line) throws IOException {
        synchronized (WRITING) {
            try (OutputStream out = new FileOutputStream(into, true)) {
                out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
            }
        }
    }
}
