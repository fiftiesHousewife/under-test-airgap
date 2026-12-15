package io.github.fiftieshousewife.airgap.localstart.console;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

// What the console shows as the loop begins: airgap's name drawn in ASCII, and what the loop does, in plain ASCII so a
// CI log keeps it as it is
final class Banner {

    static final List<String> LINES = Collections.unmodifiableList(Arrays.asList(
            "       _",
            "  __ _(_)_ __ __ _  __ _ _ __",
            " / _` | | '__/ _` |/ _` | '_ \\",
            "| (_| | | | | (_| | (_| | |_) |",
            " \\__,_|_|_|  \\__, |\\__,_| .__/",
            "             |___/      |_|      local loop",
            "",
            "Starts your application with a stand-in for each system it calls, explores its HTTP endpoints",
            "for the SQL they send, and writes what it finds as schemas and tests you can keep.",
            ""));

    private Banner() {
    }
}
