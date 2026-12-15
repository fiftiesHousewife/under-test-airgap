package io.github.fiftieshousewife.airgap.dialectcontracts;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// A column's type as the JDBC metadata of Postgres and of H2 name it, mapped to one name for both: int4 and INTEGER
// are integer, bytea and BINARY VARYING are bytes, json and jsonb are json (jsonb's difference is lost), and a text
// type with no length worth the name (text, CHARACTER LARGE OBJECT, an unbounded varchar) is text. A character type
// keeps its length, numeric its precision and scale where it has one, a time its fractional digits.
@SuppressFBWarnings(value = "IMPROPER_UNICODE",
        justification = "Type names from a database catalog, lower-cased in the root locale to compare, in a test")
final class Types {

    private static final int UNBOUNDED = 10_000_000;
    private static final int NUMERIC_UNBOUNDED = 1000;
    private static final Map<String, String> BASES = new HashMap<>();
    private static final Set<String> TIMED = new HashSet<>(Arrays.asList("timestamp", "timestamptz", "time"));

    static {
        names("varchar", "character varying", "varchar_ignorecase");
        names("char", "character", "bpchar");
        names("text", "character large object", "clob");
        names("integer", "int4", "int", "serial");
        names("bigint", "int8", "bigserial");
        names("smallint", "int2", "smallserial", "tinyint");
        names("boolean", "bool");
        names("numeric", "decimal");
        names("double", "float8", "double precision", "float");
        names("real", "float4");
        names("timestamp", "timestamp without time zone");
        names("timestamptz", "timestamp with time zone");
        names("bytes", "bytea", "binary varying", "varbinary", "blob", "binary large object");
        names("json", "jsonb");
    }

    private Types() {
    }

    private static void names(final String base, final String... names) {
        Arrays.stream(names).forEach(name -> BASES.put(name, base));
    }

    static String of(final String typeName, final int size, final int digits) {
        final String name = typeName.toLowerCase(Locale.ROOT);
        final String base = BASES.getOrDefault(name, name);
        if ("varchar".equals(base) || "char".equals(base)) {
            return sized(base, size);
        }
        return "numeric".equals(base) ? numeric(size, digits) : withDigits(base, digits);
    }

    private static String numeric(final int size, final int digits) {
        return size >= NUMERIC_UNBOUNDED ? "numeric" : "numeric(" + size + "," + digits + ")";
    }

    private static String withDigits(final String base, final int digits) {
        return TIMED.contains(base) ? base + "(" + digits + ")" : base;
    }

    private static String sized(final String base, final int size) {
        return size >= UNBOUNDED ? "text" : base + "(" + size + ")";
    }
}
