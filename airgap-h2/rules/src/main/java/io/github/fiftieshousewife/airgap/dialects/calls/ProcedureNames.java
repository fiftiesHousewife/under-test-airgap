package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

// A stubbed procedure's name as database metadata gives it: its catalog, schema and name. On Oracle a two-part name's
// first part is its package, which Oracle's driver gives as the catalog, and a three-part name's first its schema;
// elsewhere the parts are catalog, schema and name, read from the right. Matched as getProcedures matches: a null
// catalog or pattern matches any, an empty catalog only none, a pattern's % any run of characters and _ any one, in any
// case; a stub naming no schema matches any schema, since a framework fills in the user's.
final class ProcedureNames {

    private final String catalog;
    private final String schema;
    private final String name;

    private ProcedureNames(final String catalog, final String schema, final String name) {
        this.catalog = catalog;
        this.schema = schema;
        this.name = name;
    }

    static ProcedureNames of(final String procedure, final boolean packageAsCatalog) {
        final String[] parts = procedure.split("\\.");
        final String last = parts[parts.length - 1];
        final String middle = parts.length >= 2 ? parts[parts.length - 2] : null;
        final String first = parts.length == 3 ? parts[0] : null;
        return packageAsCatalog ? new ProcedureNames(middle, first, last) : new ProcedureNames(first, middle, last);
    }

    // Whether getProcedures or getProcedureColumns, given these arguments, names this procedure
    boolean matches(final Object... arguments) {
        return catalogMatches((String) arguments[0]) && (schema == null || like((String) arguments[1], schema))
                && like((String) arguments[2], name);
    }

    private boolean catalogMatches(final String given) {
        if (given == null) {
            return true;
        }
        return given.isEmpty() ? catalog == null : catalog != null && lower(given).equals(lower(catalog));
    }

    private static String lower(final String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    // Its catalog, schema and name, as a metadata row starts
    List<String> row() {
        return Arrays.asList(catalog, schema, name);
    }

    static boolean like(final String pattern, final String value) {
        if (pattern == null) {
            return true;
        }
        final StringBuilder expression = new StringBuilder();
        for (final char each : pattern.toCharArray()) {
            expression.append(wildcard(each));
        }
        return value != null && Pattern.compile(expression.toString(), Pattern.CASE_INSENSITIVE | Pattern.DOTALL)
                .matcher(value).matches();
    }

    private static String wildcard(final char each) {
        if (each == '%') {
            return ".*";
        }
        return each == '_' ? "." : Pattern.quote(String.valueOf(each));
    }
}
