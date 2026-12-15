package io.github.fiftieshousewife.airgap.localstart.schemas;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

// The column type each kind of evidence suggests: a JDBC getter or setter (getLong, setString), setNull's
// java.sql.Types number, setObject's value's class, a literal's kind, and a column's name. Types are written so H2 in
// any database's mode, Postgres and MySQL all accept them. Each type has a family and a width within it, so evidence
// in one family widens (integer, then bigint), and evidence in two is a conflict for a person.
final class SqlTypes {

    static final String TEXT = "varchar(255)";
    private static final Map<String, String> BASES = pairs("String:varchar(255) NString:varchar(255) Clob:clob"
            + " Int:integer Long:bigint Short:smallint Byte:smallint Boolean:boolean BigDecimal:numeric(19,2)"
            + " Double:double_precision Float:real Date:date Timestamp:timestamp Time:time Bytes:varbinary(255)"
            + " Blob:blob");
    private static final Map<String, String> CLASSES = pairs("String:String Integer:Int Long:Long Short:Short"
            + " Byte:Byte BigDecimal:BigDecimal BigInteger:BigDecimal Double:Double Float:Float Boolean:Boolean"
            + " Date:Timestamp LocalDate:Date LocalDateTime:Timestamp OffsetDateTime:Timestamp Instant:Timestamp"
            + " LocalTime:Time Timestamp:Timestamp Time:Time UUID:String Character:String [B:Bytes java.sql.Date:Date");
    private static final Map<String, String> NUMBERS = pairs("-7:boolean -6:smallint 5:smallint 4:integer"
            + " -5:bigint 6:double_precision 7:real 8:double_precision 2:numeric(19,2) 3:numeric(19,2)"
            + " 1:varchar(255) 12:varchar(255) -9:varchar(255) -15:varchar(255) -1:clob 2005:clob 91:date 92:time"
            + " 93:timestamp 2014:timestamp 16:boolean -2:varbinary(255) -3:varbinary(255) -4:blob 2004:blob");
    private static final Map<String, String> LITERALS = pairs("string:varchar(255) number:integer"
            + " typed-date:date typed-timestamp:timestamp typed-time:time");
    private static final Map<String, String> FAMILIES = pairs("smallint:number1 integer:number2 bigint:number3"
            + " numeric(19,2):number4 real:number5 double_precision:number6 varchar(255):text1 clob:text2"
            + " date:time1 timestamp:time2 time:clock1 boolean:boolean1 varbinary(255):binary1 blob:binary2");
    private static final Map<Pattern, String> NAMES = new LinkedHashMap<>();

    static {
        NAMES.put(Pattern.compile("^id$|_id$"), "bigint");
        NAMES.put(Pattern.compile("_(at|date|time)$|^(created|updated|modified)$"), "timestamp");
        NAMES.put(Pattern.compile("^(is|has)_"), "boolean");
    }

    private SqlTypes() {
    }

    // "key:value" pairs, split by spaces; an underscore in a value is a space
    private static Map<String, String> pairs(final String pairs) {
        final Map<String, String> map = new HashMap<>();
        for (final String pair : pairs.split(" ")) {
            final int colon = pair.lastIndexOf(':');
            map.put(pair.substring(0, colon), pair.substring(colon + 1).replace('_', ' '));
        }
        return map;
    }

    static String ofGetter(final String getter) {
        return BASES.get(getter.substring(Math.min(3, getter.length())));
    }

    static String ofSetter(final String setter) {
        if (setter.startsWith("setNull(")) {
            return NUMBERS.get(inside(setter));
        }
        if (setter.startsWith("setObject(")) {
            final String name = inside(setter);
            final String base = CLASSES.getOrDefault(name, CLASSES.get(name.substring(name.lastIndexOf('.') + 1)));
            return base == null ? null : BASES.get(base);
        }
        return ofGetter(setter);
    }

    private static String inside(final String call) {
        return call.substring(call.indexOf('(') + 1, call.length() - 1);
    }

    static String ofLiteral(final String kind) {
        return LITERALS.get(kind.replace(':', '-'));
    }

    static String ofName(final String column) {
        for (final Map.Entry<Pattern, String> name : NAMES.entrySet()) {
            if (name.getKey().matcher(column).find()) {
                return name.getValue();
            }
        }
        return null;
    }

    static String family(final String type) {
        final String family = FAMILIES.get(type.toLowerCase(Locale.ROOT));
        return family == null ? type : family.substring(0, family.length() - 1);
    }

    static int width(final String type) {
        final String family = FAMILIES.get(type.toLowerCase(Locale.ROOT));
        return family == null ? 0 : family.charAt(family.length() - 1) - '0';
    }
}
