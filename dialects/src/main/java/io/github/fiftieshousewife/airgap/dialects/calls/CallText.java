package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A call to a stored procedure in JDBC's escape form, {@code {call name(?, 'text', 3)}}, or to a function,
 * {@code {? = call name(?)}}, or in an Oracle anonymous block of one call, {@code BEGIN name(?); END;} or
 * {@code BEGIN ? := name(?); END;}, or in Transact-SQL's {@code EXEC name ?, @b = 'text'}: the procedure's name, its
 * package or schema included, each argument as written, a {@code ?} for one the application sets, and whether its
 * first parameter is the value the function returns. Null for SQL that is no such call.
 */
public final class CallText {

    private static final Pattern CALL = Pattern.compile(
            "^\\s*\\{\\s*(\\?\\s*=\\s*)?call\\s+([A-Za-z_][\\w$#]*(?:\\.[A-Za-z_][\\w$#]*){0,2})"
                    + "\\s*(?:\\((.*)\\))?\\s*}\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern BLOCK = Pattern.compile(
            "^\\s*begin\\s+(\\?\\s*:=\\s*)?([A-Za-z_][\\w$#]*(?:\\.[A-Za-z_][\\w$#]*){0,2})"
                    + "\\s*(?:\\(([^;]*)\\))?\\s*;\\s*end\\s*;?\\s*$", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern NULL = Pattern.compile("null", Pattern.CASE_INSENSITIVE);
    private static final Pattern ARGUMENT = Pattern.compile("\\s*('(?:[^']|'')*'|[^,']+)\\s*(?:,|$)");

    private final String procedure;
    private final CallArguments arguments;
    private final boolean returning;

    // Each argument is the parameter's name it is given for, or null where given by position, and its value as written
    CallText(final String procedure, final List<String[]> arguments, final boolean returning) {
        this.procedure = procedure;
        this.arguments = new CallArguments(arguments);
        this.returning = returning;
    }

    /**
     * @param sql the SQL a call was prepared with
     * @return the call it makes; null if it is no call in the escape form, an anonymous block or {@code EXEC}
     */
    public static CallText of(final String sql) {
        final Matcher call = sql == null ? null : matching(sql);
        if (call == null) {
            return sql == null ? null : ExecText.of(sql);
        }
        return new CallText(call.group(2), argumentsIn(call.group(3)), call.group(1) != null);
    }

    private static List<String[]> argumentsIn(final String written) {
        final List<String[]> arguments = new ArrayList<>();
        final String given = written == null ? "" : written.trim();
        final Matcher argument = ARGUMENT.matcher(given);
        while (!given.isEmpty() && argument.find()) {
            arguments.add(new String[] {null, argument.group(1).trim()});
        }
        return Collections.unmodifiableList(arguments);
    }

    // The escape form's match, or else an anonymous block's; null if neither matches
    private static Matcher matching(final String sql) {
        final Matcher call = CALL.matcher(sql);
        if (call.matches()) {
            return call;
        }
        final Matcher block = BLOCK.matcher(sql);
        return block.matches() ? block : null;
    }

    /** @return the procedure's name, as the call gives it */
    public String getProcedure() {
        return procedure;
    }

    /** @return whether it is a function's call, {@code {? = call f(?)}}, its first parameter the value returned */
    public boolean isReturning() {
        return returning;
    }

    /**
     * @param index a parameter's index, as the application gives it to a getter or setter, from 1
     * @param parameters the procedure's parameters, each its name and direction, in order
     * @return the name, in lower case, of the procedure's parameter the call gives at that index; null for the value
     *     a function returns, or an index the call has no placeholder for
     */
    public String nameAt(final int index, final List<String[]> parameters) {
        final List<Integer> placeholders = arguments.placeholderParameters(parameters);
        final int nth = index - (returning ? 2 : 1);
        return nth >= 0 && nth < placeholders.size() ? plainName(parameters.get(placeholders.get(nth))[0]) : null;
    }

    /** @return the name of the parameter each argument is given for, as {@code EXEC} names it, or "" for none */
    public List<String> getArgumentNames() {
        return arguments.names();
    }

    /** @return each argument as written: a {@code ?}, or a literal */
    public List<String> getArguments() {
        return arguments.written();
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
        final Map<String, String> values = arguments.literals(parameters);
        final List<Integer> placeholders = arguments.placeholderParameters(parameters);
        for (int nth = 0; nth < placeholders.size(); nth++) {
            final String name = plainName(parameters.get(placeholders.get(nth))[0]);
            values.put(name, CallValues.text(setAt(set, nth + (returning ? 2 : 1), name)));
        }
        return values;
    }

    // A parameter's name as given to a getter or setter: without SQL Server's @, in lower case
    static String plainName(final String name) {
        return (name.startsWith("@") ? name.substring(1) : name).toLowerCase(Locale.ROOT);
    }

    // The value set at the placeholder's position, or else by the parameter's name
    private static Object setAt(final Map<Object, Object> set, final int placeholder, final String name) {
        return set.containsKey(placeholder) ? set.get(placeholder) : set.get(name);
    }
}
