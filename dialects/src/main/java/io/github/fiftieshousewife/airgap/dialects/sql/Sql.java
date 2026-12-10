package io.github.fiftieshousewife.airgap.dialects.sql;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A piece of SQL for H2, built only from constant text and typed parts, so a name or a value read from a database
 * reaches the SQL only quoted. A template is constant text, with a {@code {}} for each part in order; it may hold
 * string literals of its own, but no double quote, semicolon or comment, so a quoted name joined into it by mistake is
 * caught at once. Each part is a name, quoted as H2 reads it; one of airgap's own plain names; a string literal; a
 * number; parts joined; a table as a statement the application sent names it; or a statement H2 wrote itself,
 * replayed as written.
 */
public final class Sql {

    private static final Pattern HOLE = Pattern.compile("\\{}");
    private static final Pattern LITERAL = Pattern.compile("'(?:[^']|'')*'");
    private static final Pattern UNSAFE = Pattern.compile("[\";'{}]|--|/\\*");
    private static final Pattern PLAIN_NAME = Pattern.compile("[A-Z][A-Z0-9_]*");
    private static final Pattern SEPARATOR = Pattern.compile(", | AND | OR ");
    private static final Pattern TABLE_REFERENCE = Pattern.compile("[\\w.\"]+");

    private final String sql;

    private Sql(final String sql) {
        this.sql = sql;
    }

    /**
     * @param template constant text, with a {@code {}} for each part
     * @param parts the parts, in order
     * @return the template with each part in its place
     * @throws IllegalArgumentException if the template holds a double quote, a semicolon or a comment, or the parts
     *     and the template's places differ in number
     */
    public static Sql of(final String template, final Sql... parts) {
        checked(template);
        return new Sql(filled(template, parts));
    }

    private static String filled(final String template, final Sql... parts) {
        final String[] between = HOLE.split(template, -1);
        if (between.length - 1 != parts.length) {
            throw new IllegalArgumentException(parts.length + " parts for " + template);
        }
        final StringBuilder filled = new StringBuilder(between[0]);
        for (int each = 0; each < parts.length; each++) {
            filled.append(parts[each].sql).append(between[each + 1]);
        }
        return filled.toString();
    }

    private static void checked(final String template) {
        if (UNSAFE.matcher(HOLE.matcher(LITERAL.matcher(template).replaceAll("")).replaceAll("")).find()) {
            throw new IllegalArgumentException("Not constant SQL: " + template);
        }
    }

    /** @return the name quoted, each double quote in it doubled */
    public static Sql name(final String name) {
        return new Sql('"' + name.replace("\"", "\"\"") + '"');
    }

    /** @return the schema's and the name's, quoted, as schema.name */
    public static Sql name(final String schema, final String name) {
        return of("{}.{}", name(schema), name(name));
    }

    /**
     * @param name one of airgap's own names, in capitals, unquoted so H2 folds it as the database folds names
     * @return the name
     * @throws IllegalArgumentException if it isn't capitals, digits and underscores
     */
    public static Sql plain(final String name) {
        if (!PLAIN_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Not a plain name: " + name);
        }
        return new Sql(name);
    }

    /** @return the value as a string literal, each single quote in it doubled */
    public static Sql text(final String value) {
        return new Sql("'" + value.replace("'", "''") + "'");
    }

    /** @return the number */
    public static Sql number(final long number) {
        return new Sql(Long.toString(number));
    }

    /**
     * @param separator a comma, AND or OR, with a space around it as written: ", ", " AND ", " OR "
     * @return the parts with the separator between each two
     */
    public static Sql joined(final String separator, final List<Sql> parts) {
        if (!SEPARATOR.matcher(separator).matches()) {
            throw new IllegalArgumentException("Not a separator: " + separator);
        }
        return new Sql(parts.stream().map(part -> part.sql).collect(Collectors.joining(separator)));
    }

    /**
     * @param table a table as a statement the application sent names it, such as {@code public."order"}
     * @return the table, as named
     * @throws IllegalArgumentException if it holds anything but letters, digits, underscores, dots and double quotes
     */
    public static Sql reference(final String table) {
        if (!TABLE_REFERENCE.matcher(table).matches()) {
            throw new IllegalArgumentException("Not a table: " + table);
        }
        return new Sql(table);
    }

    /** @return a statement H2's SCRIPT command wrote, replayed as written */
    public static Sql scripted(final String statement) {
        return new Sql(statement);
    }

    @Override
    public String toString() {
        return sql;
    }
}
