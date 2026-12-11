package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

// The JDBC type code of a stub's parameter type, as java.sql.Types numbers it, read from its name with any size left
// out: varchar2(20) as VARCHAR; a cursor, REF CURSOR or SYS_REFCURSOR, as OTHER, as Oracle's driver reports one; a
// type it doesn't know, or none, as OTHER too.
final class ProcedureTypes {

    static final int OTHER = 1111;

    private static final Pattern SIZE = Pattern.compile("\\s*\\(.*$");
    private static final Map<String, Integer> CODES = new HashMap<>();

    static {
        put(4, "int", "integer", "mediumint");
        put(5, "smallint");
        put(-6, "tinyint");
        put(-5, "bigint");
        put(12, "varchar", "varchar2", "nvarchar", "nvarchar2", "text", "string");
        put(1, "char", "nchar");
        put(2, "numeric", "number", "money", "smallmoney");
        put(3, "decimal", "dec");
        put(91, "date");
        put(92, "time");
        put(93, "timestamp", "datetime", "datetime2", "smalldatetime");
        put(-7, "bit");
        put(16, "boolean");
        put(8, "float", "double", "double precision");
        put(7, "real");
        put(2005, "clob", "nclob");
        put(2004, "blob", "image", "varbinary", "raw");
    }

    private ProcedureTypes() {
    }

    private static void put(final int code, final String... names) {
        Arrays.stream(names).forEach(name -> CODES.put(name, code));
    }

    static int codeOf(final String type) {
        return type == null ? OTHER : CODES.getOrDefault(baseOf(type), OTHER);
    }

    // The type's name in lower case without its size
    static String baseOf(final String type) {
        return SIZE.matcher(type.trim()).replaceFirst("").toLowerCase(Locale.ROOT);
    }

    static boolean isCursor(final String type) {
        final String base = type == null ? "" : baseOf(type).replace(" ", "").replace("_", "");
        return base.endsWith("refcursor") || "cursor".equals(base);
    }
}
