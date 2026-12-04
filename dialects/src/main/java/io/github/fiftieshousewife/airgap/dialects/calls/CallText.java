package io.github.fiftieshousewife.airgap.dialects.calls;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A call to a stored procedure in JDBC's escape form, {@code {call name(?, 'text', 3)}}: the procedure's name, its
 * package or schema included, and each argument as written, a {@code ?} for one the application sets. Null for SQL
 * that is no such call.
 */
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "A parameter's name is matched in any case, as the"
        + " database matches it")
public final class CallText {

    private static final Pattern CALL = Pattern.compile(
            "^\\s*\\{\\s*call\\s+([A-Za-z_][\\w$#]*(?:\\.[A-Za-z_][\\w$#]*){0,2})\\s*(?:\\((.*)\\))?\\s*}\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern NULL = Pattern.compile("null", Pattern.CASE_INSENSITIVE);
    private static final Pattern ARGUMENT = Pattern.compile("\\s*('(?:[^']|'')*'|[^,']+)\\s*(?:,|$)");

    private final String procedure;
    private final List<String> arguments;

    private CallText(final String procedure, final List<String> arguments) {
        this.procedure = procedure;
        this.arguments = arguments;
    }

    /**
     * @param sql the SQL a call was prepared with
     * @return the call it makes; null if it is no call in the escape form
     */
    public static CallText of(final String sql) {
        final Matcher call = sql == null ? null : CALL.matcher(sql);
        if (call == null || !call.matches()) {
            return null;
        }
        final List<String> arguments = new ArrayList<>();
        final String given = call.group(2) == null ? "" : call.group(2).trim();
        final Matcher argument = ARGUMENT.matcher(given);
        while (!given.isEmpty() && argument.find()) {
            arguments.add(argument.group(1).trim());
        }
        return new CallText(call.group(1), Collections.unmodifiableList(arguments));
    }

    /** @return the procedure's name, as the call gives it */
    public String getProcedure() {
        return procedure;
    }

    /** @return each argument as written: a {@code ?}, or a literal */
    public List<String> getArguments() {
        return new ArrayList<>(arguments);
    }

    /**
     * @param argument an argument as written
     * @return the value a literal gives, as a stub's value is written; null for {@code null} or a {@code ?}
     */
    public static String literal(final String argument) {
        if (argument.startsWith("'")) {
            return argument.substring(1, argument.length() - 1).replace("''", "'");
        }
        return "?".equals(argument) || NULL.matcher(argument).matches() ? null : CallValues.text(argument);
    }

    /**
     * @param parameters the procedure's parameters, each its name and direction, in order
     * @param set each value the application set, by its placeholder's position or by its parameter's name in lower case
     * @return each parameter's value, by its name in lower case: the value set at its placeholder or by its name, or
     *     the literal the call gives, as a stub's value is written
     */
    public Map<String, String> values(final List<String[]> parameters, final Map<Object, Object> set) {
        final Map<String, String> values = new HashMap<>();
        int placeholder = 0;
        for (int at = 0; at < arguments.size() && at < parameters.size(); at++) {
            final String name = parameters.get(at)[0].replaceFirst("^@", "").toLowerCase(Locale.ROOT);
            final boolean given = "?".equals(arguments.get(at));
            placeholder += given ? 1 : 0;
            values.put(name, given ? CallValues.text(setAt(set, placeholder, name)) : literal(arguments.get(at)));
        }
        return values;
    }

    // The value set at the placeholder's position, or else by the parameter's name
    private static Object setAt(final Map<Object, Object> set, final int placeholder, final String name) {
        return set.containsKey(placeholder) ? set.get(placeholder) : set.get(name);
    }
}
