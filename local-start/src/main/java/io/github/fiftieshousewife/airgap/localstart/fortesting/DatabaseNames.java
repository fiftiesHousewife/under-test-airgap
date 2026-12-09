package io.github.fiftieshousewife.airgap.localstart.fortesting;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.shared.ReportFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

// The names file the tests' data loader reads (the stand-in's DatabaseNames): each database the explorer's run opened,
// by the name the application's URL gave it, mapped to its system's id, the name the component opens it under. Read
// from the runs' reports in the loop's folder, from each connection the agent sent to H2: the address it was headed
// for picks the system, and the H2 database it opened is the name.
final class DatabaseNames {

    static final String FILE = "airgap/data/databases.properties";

    private DatabaseNames() {
    }

    static Map<String, String> fileFor(final File folder, final List<ExternalSystem> systems, final Layout layout)
            throws IOException {
        final Map<String, String> names = new TreeMap<>();
        for (final File report : reportsIn(folder)) {
            for (final String line : TextFiles.read(report).split("\n")) {
                named(line, systems, names);
            }
        }
        final StringBuilder text = new StringBuilder();
        names.forEach((name, id) -> text.append(name).append('=').append(id).append('\n'));
        return names.isEmpty() ? Collections.<String, String>emptyMap()
                : Collections.singletonMap(layout.resources() + FILE, text.toString());
    }

    private static void named(final String line, final List<ExternalSystem> systems, final Map<String, String> names) {
        if (!line.contains("\"redirected_to\":\"jdbc:h2:")) {
            return;
        }
        final Map<?, ?> call = Values.object(JsonText.parse(line), ReportFiles.REPORT);
        final String address = addressOf(Values.text(call, "target", ""));
        systems.stream().filter(system -> system.getAddresses().stream().anyMatch(each -> each.equals(address)
                || each.contains("//" + address + "/"))).findFirst()
                .ifPresent(system -> names.put(nameOf(Values.text(call, "redirected_to", "")), system.getId()));
    }

    // host:port of jdbc:<driver>://host:port/database, the form the agent reports every database's target in
    private static String addressOf(final String target) {
        final String rest = target.substring(target.indexOf("://") + 3);
        return rest.indexOf('/') < 0 ? rest : rest.substring(0, rest.indexOf('/'));
    }

    // The database's name in its H2 URL, jdbc:h2:mem:<name>;<settings>
    private static String nameOf(final String url) {
        final String bare = url.indexOf(';') < 0 ? url : url.substring(0, url.indexOf(';'));
        return bare.substring(bare.lastIndexOf(':') + 1);
    }

    // The report in the loop's folder, and in each folder in it of a later run
    private static List<File> reportsIn(final File folder) {
        final List<File> reports = new ArrayList<>();
        final File[] runs = folder.listFiles(File::isDirectory);
        reports.add(new File(folder, ReportFiles.REPORT));
        for (final File run : runs == null ? new File[0] : runs) {
            reports.add(new File(run, ReportFiles.REPORT));
        }
        reports.removeIf(report -> !report.isFile());
        return reports;
    }
}
