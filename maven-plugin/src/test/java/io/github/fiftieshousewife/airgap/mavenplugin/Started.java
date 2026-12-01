package io.github.fiftieshousewife.airgap.mavenplugin;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.util.Map;

// How the goal's test applications that read rates end: started, as Spring Boot says it, if the answer had a base
// currency and rates, and staying up a while; otherwise failed.
final class Started {

    private Started() {
    }

    @SuppressFBWarnings(value = {"OS_OPEN_STREAM", "DM_EXIT"},
            justification = "Standard output, open until the program ends; a test application that fails to start ends")
    static void ifRates(final String application, final String base, final Map<String, BigDecimal> rates)
            throws IOException, InterruptedException {
        try (PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8")) {
            if (base == null || rates == null || rates.isEmpty()) {
                out.println("no rates");
                System.exit(1);
            }
            out.println("Started " + application + " in 0.1 seconds");
            Thread.sleep(30_000);
        }
    }
}
