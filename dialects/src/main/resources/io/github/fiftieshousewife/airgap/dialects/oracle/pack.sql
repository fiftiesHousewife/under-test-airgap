# Run on each new stand-in database: what Oracle has and H2's Oracle mode lacks. Each statement ends with a line
# holding only /. Each function is a method of OracleFunctions, which names only java.base types.
CREATE ALIAS IF NOT EXISTS TO_NUMBER FOR 'io.github.fiftieshousewife.airgap.dialects.functions.OracleFunctions.toNumber'
/
CREATE ALIAS IF NOT EXISTS MONTHS_BETWEEN FOR 'io.github.fiftieshousewife.airgap.dialects.functions.OracleFunctions.monthsBetween'
/
# AIRGAP_SYS_CONTEXT: Oracle's SYS_CONTEXT, which the rules send here once H2 has rejected the call (90022), as
# CURRENT_SCHEMA goes to H2's own instead.
CREATE ALIAS IF NOT EXISTS AIRGAP_SYS_CONTEXT FOR 'io.github.fiftieshousewife.airgap.dialects.functions.OracleFunctions.sysContext'
/
# AIRGAP_ROUND_DATE: Oracle's ROUND of a date, to a day or the unit its format names, which the rewrites send here
# because H2's ROUND takes no date. Found by the function census.
CREATE ALIAS IF NOT EXISTS AIRGAP_ROUND_DATE FOR 'io.github.fiftieshousewife.airgap.dialects.functions.OracleDates.roundDate'
/
# DATABASE_PROPERTIES, which Hibernate's Oracle dialect reads at start: the database's character sets and its
# strings' greatest size, as a 19c database is made by default.
CREATE VIEW IF NOT EXISTS DATABASE_PROPERTIES(PROPERTY_NAME, PROPERTY_VALUE, DESCRIPTION) AS
SELECT * FROM (VALUES ('NLS_CHARACTERSET', 'AL32UTF8', 'Character set'),
    ('NLS_NCHAR_CHARACTERSET', 'AL16UTF16', 'NCHAR Character set'),
    ('MAX_STRING_SIZE', 'STANDARD', 'Maximum size of a VARCHAR2 column'))
/
# GLOBAL_NAME, which Flyway reads at start for the database's name: the stand-in's own name.
CREATE VIEW IF NOT EXISTS GLOBAL_NAME(GLOBAL_NAME) AS SELECT CAST(DATABASE() AS VARCHAR(4000))
/
# ALL_USERS, which Flyway reads at start to check its schema exists: each H2 schema, as Oracle's users are its schemas.
CREATE VIEW IF NOT EXISTS ALL_USERS(USERNAME, USER_ID, CREATED) AS
SELECT SCHEMA_NAME, CAST(0 AS INT), CAST(NULL AS TIMESTAMP) FROM INFORMATION_SCHEMA.SCHEMATA
/
# ALL_OBJECTS, which Flyway reads to see whether a schema is empty: each table, view and sequence, without the views
# this pack makes, which an empty Oracle schema doesn't hold.
CREATE VIEW IF NOT EXISTS ALL_OBJECTS(OWNER, OBJECT_NAME, OBJECT_TYPE, STATUS) AS
SELECT TABLE_SCHEMA, TABLE_NAME, CASE WHEN TABLE_TYPE = 'VIEW' THEN 'VIEW' ELSE 'TABLE' END, 'VALID'
FROM INFORMATION_SCHEMA.TABLES
WHERE TABLE_SCHEMA <> 'INFORMATION_SCHEMA'
AND TABLE_NAME NOT IN ('DATABASE_PROPERTIES', 'GLOBAL_NAME', 'ALL_USERS', 'ALL_OBJECTS', 'ALL_TAB_PRIVS',
    'SESSION_PRIVS', 'SESSION_ROLES', 'ALL_MVIEW_LOGS', 'ALL_DIMENSIONS', 'ALL_QUEUE_TABLES', 'ALL_DB_LINKS', 'ALL_CONTEXT',
    'ALL_CREDENTIALS', 'USER_CONSTRAINTS')
UNION ALL
SELECT SEQUENCE_SCHEMA, SEQUENCE_NAME, 'SEQUENCE', 'VALID' FROM INFORMATION_SCHEMA.SEQUENCES
/
# USER_CONSTRAINTS, which tools read to find a table's keys: each constraint in the connection's schema, its type as
# Oracle writes it, P a primary key, R a foreign key, U a unique key and C a check.
CREATE VIEW IF NOT EXISTS USER_CONSTRAINTS(OWNER, CONSTRAINT_NAME, CONSTRAINT_TYPE, TABLE_NAME, STATUS) AS
SELECT CONSTRAINT_SCHEMA, CONSTRAINT_NAME,
    CASE CONSTRAINT_TYPE WHEN 'PRIMARY KEY' THEN 'P' WHEN 'FOREIGN KEY' THEN 'R' WHEN 'UNIQUE' THEN 'U' ELSE 'C' END,
    TABLE_NAME, 'ENABLED'
FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA = CURRENT_SCHEMA
/
# ALL_TAB_PRIVS, SESSION_PRIVS and SESSION_ROLES, which Flyway reads to choose between the DBA_ and ALL_ views: no
# rows, as for a user granted nothing beyond its own schema, so it reads the ALL_ views.
CREATE VIEW IF NOT EXISTS ALL_TAB_PRIVS(GRANTOR, GRANTEE, TABLE_SCHEMA, TABLE_NAME, PRIVILEGE, GRANTABLE, HIERARCHY) AS
SELECT CAST(NULL AS VARCHAR(128)), CAST(NULL AS VARCHAR(128)), CAST(NULL AS VARCHAR(128)), CAST(NULL AS VARCHAR(128)),
    CAST(NULL AS VARCHAR(40)), CAST(NULL AS VARCHAR(3)), CAST(NULL AS VARCHAR(3)) FROM DUAL WHERE 1 = 0
/
CREATE VIEW IF NOT EXISTS SESSION_PRIVS(PRIVILEGE) AS SELECT CAST(NULL AS VARCHAR(40)) FROM DUAL WHERE 1 = 0
/
CREATE VIEW IF NOT EXISTS SESSION_ROLES(ROLE) AS SELECT CAST(NULL AS VARCHAR(128)) FROM DUAL WHERE 1 = 0
/
# ALL_MVIEW_LOGS, ALL_DIMENSIONS, ALL_QUEUE_TABLES, ALL_DB_LINKS, ALL_CONTEXT and ALL_CREDENTIALS, which Flyway reads
# to see whether a schema is empty: no rows, as a stand-in holds none of these objects.
CREATE VIEW IF NOT EXISTS ALL_MVIEW_LOGS(LOG_OWNER, MASTER) AS
SELECT CAST(NULL AS VARCHAR(128)), CAST(NULL AS VARCHAR(128)) FROM DUAL WHERE 1 = 0
/
CREATE VIEW IF NOT EXISTS ALL_DIMENSIONS(OWNER, DIMENSION_NAME) AS
SELECT CAST(NULL AS VARCHAR(128)), CAST(NULL AS VARCHAR(128)) FROM DUAL WHERE 1 = 0
/
CREATE VIEW IF NOT EXISTS ALL_QUEUE_TABLES(OWNER, QUEUE_TABLE) AS
SELECT CAST(NULL AS VARCHAR(128)), CAST(NULL AS VARCHAR(128)) FROM DUAL WHERE 1 = 0
/
CREATE VIEW IF NOT EXISTS ALL_DB_LINKS(OWNER, DB_LINK) AS
SELECT CAST(NULL AS VARCHAR(128)), CAST(NULL AS VARCHAR(128)) FROM DUAL WHERE 1 = 0
/
CREATE VIEW IF NOT EXISTS ALL_CONTEXT(SCHEMA, NAMESPACE) AS
SELECT CAST(NULL AS VARCHAR(128)), CAST(NULL AS VARCHAR(128)) FROM DUAL WHERE 1 = 0
/
CREATE VIEW IF NOT EXISTS ALL_CREDENTIALS(OWNER, CREDENTIAL_NAME) AS
SELECT CAST(NULL AS VARCHAR(128)), CAST(NULL AS VARCHAR(128)) FROM DUAL WHERE 1 = 0
/
# NEXT_DAY: the first day after the date that falls on the named day of the week, the time of day kept. The day is
# named in English, in full or by its first three letters, as an AMERICAN session names it. Found by the function
# census.
CREATE ALIAS IF NOT EXISTS NEXT_DAY AS $$
java.time.LocalDateTime nextDay(java.time.LocalDateTime date, String day) {
    if (date == null || day == null) {
        return null;
    }
    String name = day.trim().toUpperCase(java.util.Locale.ROOT);
    for (java.time.DayOfWeek each : java.time.DayOfWeek.values()) {
        if (name.equals(each.name()) || name.equals(each.name().substring(0, 3))) {
            return date.with(java.time.temporal.TemporalAdjusters.next(each));
        }
    }
    throw new IllegalArgumentException("not a day of the week: " + day);
}
$$
/
# AIRGAP_TRUNC_DATE: Oracle's TRUNC of a date to a unit its format names, which the rewrites send here because H2's
# TRUNC takes no format for a date. A week by D, DY or DAY starts on Sunday, as in an AMERICA territory.
CREATE ALIAS IF NOT EXISTS AIRGAP_TRUNC_DATE AS $$
java.time.LocalDateTime truncDate(java.time.LocalDateTime date, String format) {
    if (date == null || format == null) {
        return null;
    }
    String unit = format.trim().toUpperCase(java.util.Locale.ROOT);
    java.time.LocalDateTime day = date.truncatedTo(java.time.temporal.ChronoUnit.DAYS);
    if (unit.matches("S?YYYY|S?YEAR|YYY|YY|Y")) {
        return day.withDayOfYear(1);
    } else if ("Q".equals(unit)) {
        return day.withDayOfMonth(1).withMonth((date.getMonthValue() - 1) / 3 * 3 + 1);
    } else if (unit.matches("MONTH|MON|MM|RM")) {
        return day.withDayOfMonth(1);
    } else if ("IW".equals(unit)) {
        return day.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
    } else if (unit.matches("D|DY|DAY")) {
        return day.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.SUNDAY));
    } else if (unit.matches("DDD|DD|J")) {
        return day;
    } else if (unit.matches("HH|HH12|HH24")) {
        return date.truncatedTo(java.time.temporal.ChronoUnit.HOURS);
    } else if ("MI".equals(unit)) {
        return date.truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
    }
    throw new IllegalArgumentException("not a format TRUNC of a date takes here: " + format);
}
$$
/
# NUMTODSINTERVAL: a number of days, hours, minutes or seconds as an interval, to add to a date. Found by the
# function census.
CREATE ALIAS IF NOT EXISTS NUMTODSINTERVAL AS $$
java.time.Duration numToDsInterval(java.math.BigDecimal amount, String unit) {
    if (amount == null || unit == null) {
        return null;
    }
    String name = unit.trim().toUpperCase(java.util.Locale.ROOT);
    long seconds = "DAY".equals(name) ? 86400 : "HOUR".equals(name) ? 3600 : "MINUTE".equals(name) ? 60
            : "SECOND".equals(name) ? 1 : 0;
    if (seconds == 0) {
        throw new IllegalArgumentException("not a unit NUMTODSINTERVAL takes: " + unit);
    }
    java.math.BigDecimal nanos = amount.multiply(java.math.BigDecimal.valueOf(seconds * 1000000000L));
    return java.time.Duration.ofNanos(nanos.setScale(0, java.math.RoundingMode.HALF_UP).longValueExact());
}
$$
/
# NUMTOYMINTERVAL: a number of years or months as an interval, to add to a date. Found by the function census.
CREATE ALIAS IF NOT EXISTS NUMTOYMINTERVAL AS $$
java.time.Period numToYmInterval(java.math.BigDecimal amount, String unit) {
    if (amount == null || unit == null) {
        return null;
    }
    String name = unit.trim().toUpperCase(java.util.Locale.ROOT);
    if (!"YEAR".equals(name) && !"MONTH".equals(name)) {
        throw new IllegalArgumentException("not a unit NUMTOYMINTERVAL takes: " + unit);
    }
    java.math.BigDecimal months = "YEAR".equals(name) ? amount.multiply(java.math.BigDecimal.valueOf(12)) : amount;
    return java.time.Period.ofMonths(months.setScale(0, java.math.RoundingMode.HALF_UP).intValueExact()).normalized();
}
$$
/
# INITCAP: each word's first letter in capitals and the rest in small letters, a word being letters and digits.
# Found by the function census.
CREATE ALIAS IF NOT EXISTS INITCAP AS $$
String initcap(String text) {
    if (text == null) {
        return null;
    }
    StringBuilder capped = new StringBuilder(text.length());
    boolean start = true;
    for (char each : text.toCharArray()) {
        capped.append(start ? Character.toUpperCase(each) : Character.toLowerCase(each));
        start = !Character.isLetterOrDigit(each);
    }
    return capped.toString();
}
$$
/
# LENGTHB: the text's length in bytes, in AL32UTF8, the character set a 19c database is made with. Found by the
# function census.
CREATE ALIAS IF NOT EXISTS LENGTHB AS $$
Integer lengthb(String text) {
    return text == null ? null : text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
}
$$
/
# AIRGAP_INSTR: Oracle's INSTR with a start and an occurrence, which the rewrites send here because H2's INSTR takes
# no occurrence. A negative start counts from the end and searches backwards; matches may overlap, as Oracle's do.
CREATE ALIAS IF NOT EXISTS AIRGAP_INSTR AS $$
Integer instr(String text, String part, Integer start, Integer occurrence) {
    if (text == null || part == null || start == null || occurrence == null) {
        return null;
    }
    if (occurrence < 1) {
        throw new IllegalArgumentException("argument '" + occurrence + "' is out of range");
    }
    int found = start > 0 ? start - 2 : text.length() + start + 1;
    for (int count = 0; count < occurrence && start != 0; count++) {
        found = start > 0 ? text.indexOf(part, found + 1) : text.lastIndexOf(part, found - 1);
        if (found < 0) {
            return 0;
        }
    }
    return start == 0 ? 0 : found + 1;
}
$$
/
# REGEXP_INSTR: where the pattern first matches in the text, counted from 1, or 0 if nowhere. Its pattern is read as
# Java reads one, which agrees with Oracle's on everyday patterns. Found by the function census.
CREATE ALIAS IF NOT EXISTS REGEXP_INSTR AS $$
Integer regexpInstr(String text, String pattern) {
    if (text == null || pattern == null) {
        return null;
    }
    java.util.regex.Matcher match = java.util.regex.Pattern.compile(pattern).matcher(text);
    return match.find() ? match.start() + 1 : 0;
}
$$
/
# REGEXP_COUNT: how many times the pattern matches in the text, read as REGEXP_INSTR reads it. Found by the function
# census.
CREATE ALIAS IF NOT EXISTS REGEXP_COUNT AS $$
Integer regexpCount(String text, String pattern) {
    if (text == null || pattern == null) {
        return null;
    }
    java.util.regex.Matcher match = java.util.regex.Pattern.compile(pattern).matcher(text);
    int count = 0;
    while (match.find()) {
        count++;
    }
    return count;
}
$$
/
# REMAINDER: the first number less the second times the whole number nearest their quotient, the even one when the
# quotient is halfway, so the result may be negative where MOD's isn't. Found by the function census.
CREATE ALIAS IF NOT EXISTS REMAINDER AS $$
java.math.BigDecimal remainder(java.math.BigDecimal dividend, java.math.BigDecimal divisor) {
    if (dividend == null || divisor == null) {
        return null;
    }
    java.math.BigDecimal nearest = dividend.divide(divisor, java.math.MathContext.DECIMAL128)
            .setScale(0, java.math.RoundingMode.HALF_EVEN);
    return dividend.subtract(divisor.multiply(nearest));
}
$$
/
# EMPTY_CLOB and EMPTY_BLOB: a large object holding nothing, which is not null, so an application can select it
# FOR UPDATE and write to it. Text holding nothing would be null in H2's Oracle mode, as '' is. Found by the function
# census.
CREATE ALIAS IF NOT EXISTS EMPTY_CLOB AS $$
java.sql.Clob emptyClob(java.sql.Connection connection) throws java.sql.SQLException {
    return connection.createClob();
}
$$
/
CREATE ALIAS IF NOT EXISTS EMPTY_BLOB AS $$
java.sql.Blob emptyBlob(java.sql.Connection connection) throws java.sql.SQLException {
    return connection.createBlob();
}
$$
/
# TO_CLOB: the text as it is. H2 reads text from a CLOB and a VARCHAR alike. Found by the function census.
CREATE ALIAS IF NOT EXISTS TO_CLOB AS $$
String toClob(String text) {
    return text;
}
$$
/
# TO_NCHAR: the text as it is, in the national character set, which H2 doesn't keep apart. A number or a date is
# written as text by H2's conversion. Found by the function census.
CREATE ALIAS IF NOT EXISTS TO_NCHAR AS $$
String toNchar(String text) {
    return text;
}
$$
/
