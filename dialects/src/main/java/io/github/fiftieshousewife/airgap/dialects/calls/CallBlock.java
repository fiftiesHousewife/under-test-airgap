package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An Oracle anonymous block of two or more procedure calls and nothing else, {@code BEGIN a(?, 'x'); b(?); END;}, as an
 * application sends to set a context on each connection: each call in order, its arguments as written. Null for a
 * block holding anything else, such as an assignment, an IF or a COMMIT, which is left to the database.
 */
public final class CallBlock {

    private static final Pattern BLOCK = Pattern.compile("^\\s*begin\\s+(.*?)\\s*end\\s*;?\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern ONE_CALL = Pattern.compile(
            "^([A-Za-z_][\\w$#]*(?:\\.[A-Za-z_][\\w$#]*){0,2})\\s*(?:\\((.*)\\))?$", Pattern.DOTALL);
    private static final Set<String> NOT_CALLS = new HashSet<>(Arrays.asList("null", "commit", "rollback", "return",
            "exit", "raise", "savepoint", "goto"));

    private final List<CallText> calls;

    private CallBlock(final List<CallText> calls) {
        this.calls = Collections.unmodifiableList(calls);
    }

    /**
     * @param sql the SQL a statement was prepared with
     * @return the block of calls it is; null if it is no block, a block of one call, which CallText reads, or a block
     *     holding anything but calls
     */
    public static CallBlock of(final String sql) {
        if (sql == null) {
            return null;
        }
        final Matcher block = BLOCK.matcher(sql);
        final List<CallText> calls = block.matches() ? callsIn(block.group(1)) : Collections.emptyList();
        return calls.size() < 2 ? null : new CallBlock(calls);
    }

    // Each statement's call; none if a statement is anything else
    private static List<CallText> callsIn(final String body) {
        final List<CallText> calls = new ArrayList<>();
        for (final String statement : statements(body)) {
            final Matcher call = ONE_CALL.matcher(statement);
            if (!call.matches() || NOT_CALLS.contains(call.group(1).toLowerCase(Locale.ROOT))) {
                return Collections.emptyList();
            }
            calls.add(new CallText(call.group(1), CallText.argumentsIn(call.group(2)), false));
        }
        return calls;
    }

    // The statements between BEGIN and END, split at each semicolon outside a quoted text
    private static List<String> statements(final String body) {
        final List<String> statements = new ArrayList<>();
        final StringBuilder statement = new StringBuilder();
        boolean quoted = false;
        for (final char each : body.toCharArray()) {
            quoted ^= each == '\'';
            if (each == ';' && !quoted) {
                statements.add(statement.toString().trim());
                statement.setLength(0);
            } else {
                statement.append(each);
            }
        }
        statements.add(statement.toString().trim());
        statements.removeIf(String::isEmpty);
        return statements;
    }

    /** @return each call, in the order the block makes them */
    public List<CallText> getCalls() {
        return calls;
    }

    /**
     * @param call a call's position in the block, from 0
     * @return how many placeholders the calls before it hold, so its first is the next index the application sets
     */
    public int placeholdersBefore(final int call) {
        int count = 0;
        for (int each = 0; each < call; each++) {
            count += Collections.frequency(calls.get(each).getArguments(), "?");
        }
        return count;
    }
}
