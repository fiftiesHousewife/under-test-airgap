package io.github.fiftieshousewife.airgap.agent;

import java.io.File;
import java.nio.file.Path;

/**
 * The files the agent keeps beside its report only in a start by the local-start loop, for the loop to read: each
 * named {@code <report>-<kind>.jsonl}.
 */
public final class LocalStartFiles {

    private static final String REPORT_ENDING = ".jsonl";

    private LocalStartFiles() {
    }

    /**
     * @param report the agent's report
     * @param run the kind of JVM
     * @param kind what the file holds, such as {@code routes}
     * @return the file beside the report, or null outside a local start
     */
    public static File beside(final Path report, final String run, final String kind) {
        final Path name = report.getFileName();
        if (!Settings.LOCAL_START.equals(run) || name == null) {
            return null;
        }
        final String text = name.toString();
        final String bare = text.endsWith(REPORT_ENDING)
                ? text.substring(0, text.length() - REPORT_ENDING.length()) : text;
        return report.resolveSibling(bare + "-" + kind + REPORT_ENDING).toFile();
    }
}
