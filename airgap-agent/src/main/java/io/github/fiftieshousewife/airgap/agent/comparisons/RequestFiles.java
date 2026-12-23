package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

// The folder of a file for each request the explorer sent: <id>.jsonl, the outcomes its code's comparisons came to,
// written as <id>.part while the request runs and renamed as it ends, so a file under the request's name is whole;
// and <id>.wanted, which the explorer may write before it sends the request, the places whose values it wants kept,
// one a line as class.method:line#comparison. A request whose id isn't a plain name, of letters, digits, dots, dashes
// and underscores, has no file, so no id names a file elsewhere
final class RequestFiles {

    private static final Pattern PLAIN = Pattern.compile("[A-Za-z0-9_-][A-Za-z0-9._-]{0,99}");
    private static volatile Path folder;

    private RequestFiles() {
    }

    static void open(final Path into) {
        folder = into;
    }

    static void append(final String id, final List<String> lines) {
        final Path into = folder;
        if (into != null && PLAIN.matcher(id).matches()) {
            Lines.append(into.resolve(id + ".part").toFile(), lines);
        }
    }

    static void ended(final String id) {
        final Path into = folder;
        if (into != null && PLAIN.matcher(id).matches()) {
            Lines.completed(into.resolve(id + ".part"), into.resolve(id + ".jsonl"));
        }
    }

    // The places whose values the explorer wants kept for the request, or null where it listed none
    static Set<String> wanted(final String id) {
        final Path in = folder;
        if (in == null || !PLAIN.matcher(id).matches()) {
            return null;
        }
        final List<String> read = Lines.read(in.resolve(id + ".wanted").toFile());
        return read == null ? null : new HashSet<>(read);
    }
}
