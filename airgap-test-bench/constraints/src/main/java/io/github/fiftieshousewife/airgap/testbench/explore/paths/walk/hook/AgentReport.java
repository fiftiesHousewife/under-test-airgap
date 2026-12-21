package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.EnteredRecords;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

// The agent's report, calls.jsonl, and the records it keeps beside it: the stand-in's H2 servers, for the database's
// catalog, and the methods each request entered, for the methods the requests to a handler were seen to run
final class AgentReport {

    private static final String REPORT = ".jsonl";
    private final Path report;

    AgentReport(final Path report) {
        this.report = report;
    }

    Path servers() {
        return beside("-h2-servers");
    }

    // Every method the requests that entered the handler entered, by its class, name and descriptor
    Set<MethodRef> enteredWith(final MethodRef handler) throws IOException {
        return EnteredRecords.enteredWith(beside("-entered"), written(handler))
                .stream()
                .map(AgentReport::parsed)
                .collect(Collectors.toSet());
    }

    private Path beside(final String kind) {
        final String name = String.valueOf(report.getFileName());
        return report.resolveSibling(name.substring(0, name.length() - REPORT.length()) + kind + REPORT);
    }

    // As the agent writes a method: its class's binary name, a dot, its name and its descriptor
    static String written(final MethodRef m) {
        return m.getOwner().replace('/', '.') + "." + m.getName() + m.getDesc();
    }

    static MethodRef parsed(final String written) {
        final int open = written.indexOf('(');
        final String head = open < 0 ? written : written.substring(0, open);
        final int dot = head.lastIndexOf('.');
        return new MethodRef(head.substring(0, Math.max(dot, 0)).replace('.', '/'), head.substring(dot + 1),
                open < 0 ? "" : written.substring(open));
    }
}
