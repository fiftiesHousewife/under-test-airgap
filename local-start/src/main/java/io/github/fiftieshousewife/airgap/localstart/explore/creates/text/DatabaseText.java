package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.regex.Pattern;

// The parts of an exception's message the database wrote, which name columns rather than fields: each SQL statement,
// from its first word to the end of its line or the bracket closing it, and a foreign key's description of the
// columns it joins
@SuppressFBWarnings(value = "REDOS", justification = "Run only on exceptions of the application on this machine, each"
        + " repeat a class that stops at its own end")
final class DatabaseText {

    private static final Pattern STATEMENT = Pattern.compile(
            "(?i)\\b(?:insert into|delete from|update|select)\\s[^\\]\\n]*");
    private static final Pattern FOREIGN_KEY = Pattern.compile(
            "(?i)\\bforeign key\\([^)]*\\) references [^(]*\\([^)]*\\)");

    private DatabaseText() {
    }

    static String without(final String message) {
        return FOREIGN_KEY.matcher(STATEMENT.matcher(message).replaceAll(" ")).replaceAll(" ");
    }
}
