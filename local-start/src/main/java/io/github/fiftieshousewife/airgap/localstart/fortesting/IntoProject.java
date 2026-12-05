package io.github.fiftieshousewife.airgap.localstart.fortesting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import java.io.File;
import java.io.IOException;

// A file of the component written for testing, written where it goes, but never over a file the project has: a
// different one is written beside it, its name ending .proposed, for a person to compare.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The start's own command and the build's root")
final class IntoProject {

    private IntoProject() {
    }

    // A console row saying what was written where, or why not
    static String write(final File file, final String text) throws IOException {
        if (!file.isFile()) {
            TextFiles.write(file, text);
            return "[+] wrote " + file;
        }
        if (TextFiles.read(file).equals(text)) {
            return "[=] " + file + " is already as written";
        }
        final File proposed = new File(file.getPath() + ".proposed");
        TextFiles.write(proposed, text);
        return "[-] " + file + " is the project's own, so this one is in " + proposed;
    }
}
