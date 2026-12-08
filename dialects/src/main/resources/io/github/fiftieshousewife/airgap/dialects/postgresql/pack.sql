# Run on each new stand-in database: what Postgres has and H2 lacks. Each statement ends with a line holding only /.
CREATE ALIAS IF NOT EXISTS SETVAL AS $$
long setval(java.sql.Connection connection, String name, long value, boolean called) throws java.sql.SQLException {
    long next = called ? value + 1 : value;
    String sequence = name.toLowerCase();
    try (java.sql.Statement statement = connection.createStatement()) {
        java.sql.ResultSet found = statement.executeQuery("SELECT COUNT(*) FROM INFORMATION_SCHEMA.SEQUENCES"
                + " WHERE SEQUENCE_NAME = '" + sequence.replace("'", "''") + "'");
        found.next();
        if (found.getInt(1) > 0) {
            statement.execute("ALTER SEQUENCE " + sequence + " RESTART WITH " + next);
        } else if (sequence.endsWith("_seq")) {
            String tableAndColumn = sequence.substring(0, sequence.length() - 4);
            int split = tableAndColumn.lastIndexOf('_');
            statement.execute("ALTER TABLE " + tableAndColumn.substring(0, split) + " ALTER COLUMN "
                    + tableAndColumn.substring(split + 1) + " RESTART WITH " + next);
        }
    }
    return value;
}
$$
/
CREATE ALIAS IF NOT EXISTS UUID_GENERATE_V4 FOR 'java.util.UUID.randomUUID'
/
CREATE VIEW IF NOT EXISTS PG_INDEXES(SCHEMANAME, TABLENAME, INDEXNAME, INDEXDEF) AS
SELECT LOWER(TABLE_SCHEMA), LOWER(TABLE_NAME), LOWER(INDEX_NAME), CAST(NULL AS VARCHAR)
FROM INFORMATION_SCHEMA.INDEXES
/
CREATE VIEW IF NOT EXISTS PG_SETTINGS(NAME, SETTING) AS SELECT CAST(NULL AS VARCHAR), CAST(NULL AS VARCHAR) WHERE FALSE
/
CREATE ALIAS IF NOT EXISTS AIRGAP_DATE AS $$
java.time.LocalDate date(java.time.LocalDate value) {
    return value;
}
$$
/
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
CREATE ALIAS IF NOT EXISTS STRPOS AS $$
Integer strpos(String text, String part) {
    return text == null || part == null ? null : text.indexOf(part) + 1;
}
$$
/
CREATE ALIAS IF NOT EXISTS REVERSE AS $$
String reverse(String text) {
    return text == null ? null : new StringBuilder(text).reverse().toString();
}
$$
/
CREATE ALIAS IF NOT EXISTS SPLIT_PART AS $$
String splitPart(String text, String delimiter, int field) {
    if (text == null || delimiter == null) {
        return null;
    }
    String[] parts = text.split(java.util.regex.Pattern.quote(delimiter), -1);
    return field >= 1 && field <= parts.length ? parts[field - 1] : "";
}
$$
/
CREATE ALIAS IF NOT EXISTS MD5 AS $$
String md5(String text) throws java.security.NoSuchAlgorithmException {
    if (text == null) {
        return null;
    }
    byte[] digest = java.security.MessageDigest.getInstance("MD5")
            .digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    StringBuilder hex = new StringBuilder();
    for (byte each : digest) {
        hex.append(String.format("%02x", each));
    }
    return hex.toString();
}
$$
/
CREATE ALIAS IF NOT EXISTS DIV AS $$
java.math.BigDecimal div(java.math.BigDecimal dividend, java.math.BigDecimal divisor) {
    return dividend == null || divisor == null ? null
            : dividend.divide(divisor, 0, java.math.RoundingMode.DOWN);
}
$$
/
CREATE ALIAS IF NOT EXISTS CLOCK_TIMESTAMP AS $$
java.time.OffsetDateTime clockTimestamp() {
    return java.time.OffsetDateTime.now();
}
$$
/
CREATE ALIAS IF NOT EXISTS STATEMENT_TIMESTAMP AS $$
java.time.OffsetDateTime statementTimestamp() {
    return java.time.OffsetDateTime.now();
}
$$
/
CREATE ALIAS IF NOT EXISTS TRANSACTION_TIMESTAMP AS $$
java.time.OffsetDateTime transactionTimestamp() {
    return java.time.OffsetDateTime.now();
}
$$
/
CREATE ALIAS IF NOT EXISTS DATE_PART AS $$
Double datePart(String field, java.time.LocalDateTime time) {
    if (field == null || time == null) {
        return null;
    }
    switch (field.toLowerCase(java.util.Locale.ROOT)) {
        case "year": return (double) time.getYear();
        case "quarter": return (double) ((time.getMonthValue() + 2) / 3);
        case "month": return (double) time.getMonthValue();
        case "day": return (double) time.getDayOfMonth();
        case "hour": return (double) time.getHour();
        case "minute": return (double) time.getMinute();
        case "second": return time.getSecond() + time.getNano() / 1e9;
        case "dow": return (double) (time.getDayOfWeek().getValue() % 7);
        case "doy": return (double) time.getDayOfYear();
        case "week": return (double) time.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        case "epoch": return (double) time.toEpochSecond(java.time.ZoneOffset.UTC) + time.getNano() / 1e9;
        default: throw new IllegalArgumentException("unit \"" + field + "\" not recognized");
    }
}
$$
/
CREATE ALIAS IF NOT EXISTS MAKE_DATE AS $$
java.time.LocalDate makeDate(int year, int month, int day) {
    return java.time.LocalDate.of(year, month, day);
}
$$
/
CREATE ALIAS IF NOT EXISTS PG_ADVISORY_LOCK AS $$
void pgAdvisoryLock(long key) {
}
$$
/
CREATE ALIAS IF NOT EXISTS PG_TRY_ADVISORY_LOCK AS $$
boolean pgTryAdvisoryLock(long key) {
    return true;
}
$$
/
CREATE ALIAS IF NOT EXISTS PG_ADVISORY_UNLOCK AS $$
boolean pgAdvisoryUnlock(long key) {
    return true;
}
$$
/
# Postgres's json_array_elements, joined LATERAL to the row whose JSON it splits; H2 can't join a function to an
# earlier table's row, so a rule joins this instead: every element of every array in the table's column, beside the
# array it came from, joined on that array. Found in Fineract's JobExecutionRepository.
CREATE ALIAS IF NOT EXISTS AIRGAP_JSON_ELEMENTS AS $$
java.sql.ResultSet elements(java.sql.Connection connection, String table, String column) throws java.sql.SQLException {
    org.h2.tools.SimpleResultSet rows = new org.h2.tools.SimpleResultSet();
    rows.addColumn("AIRGAP_SOURCE", java.sql.Types.VARCHAR, Integer.MAX_VALUE, 0);
    rows.addColumn("AIRGAP_ELEMENT", java.sql.Types.VARCHAR, Integer.MAX_VALUE, 0);
    if (connection.getMetaData().getURL().startsWith("jdbc:columnlist:")) {
        return rows;
    }
    if (!table.matches("\\w+") || !column.matches("\\w+")) {
        throw new java.sql.SQLException("AIRGAP_JSON_ELEMENTS takes a plain table and column name");
    }
    try (java.sql.Statement statement = connection.createStatement();
            java.sql.ResultSet found = statement.executeQuery("SELECT DISTINCT CAST(" + column + " AS VARCHAR) FROM "
                    + table)) {
        while (found.next()) {
            String json = found.getString(1);
            if (json == null || !json.trim().startsWith("[")) {
                continue;
            }
            String text = json.trim();
            int depth = 0;
            int start = 1;
            boolean quoted = false;
            for (int at = 1; at < text.length(); at++) {
                char c = text.charAt(at);
                if (quoted) {
                    if (c == '\\') {
                        at++;
                    } else if (c == '"') {
                        quoted = false;
                    }
                } else if (c == '"') {
                    quoted = true;
                } else if (c == '[' || c == '{') {
                    depth++;
                } else if ((c == ']' || c == '}') && depth > 0) {
                    depth--;
                } else if ((c == ',' || c == ']') && depth == 0) {
                    String element = text.substring(start, at).trim();
                    if (!element.isEmpty()) {
                        rows.addRow(json, element);
                    }
                    start = at + 1;
                }
            }
        }
    }
    return rows;
}
$$
/
# Postgres's ->> operator: the text of one key of a JSON object, or null; a rule turns json ->> key into a call.
CREATE ALIAS IF NOT EXISTS AIRGAP_JSON_TEXT AS $$
String text(String json, String key) {
    if (json == null || key == null) {
        return null;
    }
    String object = json.trim();
    String wanted = "\"" + key.replace("\"", "\\\"") + "\"";
    int depth = 0;
    boolean quoted = false;
    for (int at = 0; at < object.length(); at++) {
        char c = object.charAt(at);
        if (quoted) {
            if (c == '\\') {
                at++;
            } else if (c == '"') {
                quoted = false;
            }
        } else if (c == '{' || c == '[') {
            depth++;
        } else if (c == '}' || c == ']') {
            depth--;
        } else if (c == '"' && depth == 1 && object.startsWith(wanted, at)
                && object.substring(at + wanted.length()).trim().startsWith(":")) {
            return valueAt(object, object.indexOf(':', at + wanted.length()) + 1);
        } else if (c == '"') {
            quoted = true;
        }
    }
    return null;
}

static String valueAt(String object, int from) {
    String rest = object.substring(from).trim();
    if (rest.startsWith("\"")) {
        StringBuilder value = new StringBuilder();
        for (int at = 1; at < rest.length() && rest.charAt(at) != '"'; at++) {
            char c = rest.charAt(at);
            value.append(c == '\\' ? rest.charAt(++at) : c);
        }
        return value.toString();
    }
    int end = 0;
    while (end < rest.length() && ",}]".indexOf(rest.charAt(end)) < 0) {
        end++;
    }
    String bare = rest.substring(0, end).trim();
    return "null".equals(bare) ? null : bare;
}
$$
/
