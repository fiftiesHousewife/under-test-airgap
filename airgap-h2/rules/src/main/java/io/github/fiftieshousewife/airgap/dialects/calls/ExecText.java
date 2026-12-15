package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A call in Transact-SQL, as SQL Server and Sybase take it: EXEC or EXECUTE, the procedure's name, its owner or
// database included and any part in brackets, then its arguments, each a ?, a literal or N'text', given by position or
// as @name = value (a space after the @ allowed, as a statement's recorded shape writes it), and marked OUTPUT or not.
// Null for SQL that is no such call, a status kept in a variable included.
final class ExecText {

    private static final String NAME_PART = "(?:\\[[^\\]]+]|[A-Za-z_#][\\w$#]*)";
    private static final Pattern EXEC = Pattern.compile("^\\s*exec(?:ute)?\\s+(" + NAME_PART + "(?:\\." + NAME_PART
            + "){0,2})(?:\\s+(.*?))?\\s*;?\\s*$", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern ARGUMENT = Pattern.compile("\\G\\s*(?:@\\s*([\\w$#]+)\\s*=\\s*)?"
            + "(N?'(?:[^']|'')*'|[^,'\\s]+)(?:\\s+out(?:put)?)?\\s*(?:,|$)", Pattern.CASE_INSENSITIVE);

    private ExecText() {
    }

    static CallText of(final String sql) {
        final Matcher exec = EXEC.matcher(sql);
        if (!exec.matches()) {
            return null;
        }
        final List<String[]> arguments = argumentsIn(exec.group(2) == null ? "" : exec.group(2));
        return arguments == null ? null : new CallText(exec.group(1).replace("[", "").replace("]", ""), arguments,
                false);
    }

    // Each argument's parameter name, or null, and its value as written; null if any argument can't be read
    private static List<String[]> argumentsIn(final String written) {
        final List<String[]> arguments = new ArrayList<>();
        final Matcher argument = ARGUMENT.matcher(written);
        int end = 0;
        while (argument.find()) {
            arguments.add(new String[] {argument.group(1) == null ? null : "@" + argument.group(1),
                    unprefixed(argument.group(2))});
            end = argument.end();
        }
        return end == written.length() ? arguments : null;
    }

    // A literal as the escape form writes it: N'text' as 'text'
    private static String unprefixed(final String value) {
        return value.toUpperCase(Locale.ROOT).startsWith("N'") ? value.substring(1) : value;
    }
}
