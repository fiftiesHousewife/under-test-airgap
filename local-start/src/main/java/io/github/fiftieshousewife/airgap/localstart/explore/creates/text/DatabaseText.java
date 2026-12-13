package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.util.regex.Pattern;

// The parts of an exception's message the database wrote, which name columns rather than fields: each SQL statement,
// to the end of its line or the bracket closing it, and a foreign key's description of the columns it joins
final class DatabaseText {

    private static final Pattern STATEMENT = Pattern.compile(
            "(?i)\\b(?:insert into|delete from|update \\S+ set|select [^\\]\\n]* from)\\s[^\\]\\n]*");
    private static final Pattern FOREIGN_KEY = Pattern.compile(
            "(?i)\\bforeign key\\s*\\([^)]*\\)\\s*references\\s+[^\\s(]+\\s*\\([^)]*\\)");

    private DatabaseText() {
    }

    static String without(final String message) {
        return FOREIGN_KEY.matcher(STATEMENT.matcher(message).replaceAll(" ")).replaceAll(" ");
    }
}
