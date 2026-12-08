# Run on each new stand-in database: what SQL Server has and H2 lacks. Each statement ends with a line holding only /.
# Each function returns what SQL Server returns, and NULL for a NULL argument. Found by the function census.
# GETUTCDATE() and SYSUTCDATETIME() return the time in UTC, with no zone. H2 has no such function, and casting
# CURRENT_TIMESTAMP AT TIME ZONE 'UTC' gives the local time back, so these read Java's clock in UTC.
CREATE ALIAS IF NOT EXISTS GETUTCDATE AS $$
java.time.LocalDateTime getutcdate() {
    return java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
}
$$
/
CREATE ALIAS IF NOT EXISTS SYSUTCDATETIME AS $$
java.time.LocalDateTime sysutcdatetime() {
    return java.time.LocalDateTime.now(java.time.ZoneOffset.UTC);
}
$$
/
# EOMONTH(date, months) returns the last day of the date's month, the given number of months on.
CREATE ALIAS IF NOT EXISTS EOMONTH AS $$
java.time.LocalDate eomonth(java.time.LocalDate date, Integer... months) {
    if (date == null || months.length > 0 && months[0] == null) {
        return null;
    }
    java.time.LocalDate moved = date.plusMonths(months.length > 0 ? months[0] : 0);
    return moved.withDayOfMonth(moved.lengthOfMonth());
}
$$
/
CREATE ALIAS IF NOT EXISTS DATEFROMPARTS AS $$
java.time.LocalDate datefromparts(Integer year, Integer month, Integer day) {
    if (year == null || month == null || day == null) {
        return null;
    }
    return java.time.LocalDate.of(year, month, day);
}
$$
/
# A date or time as text in one of CONVERT's styles, for the rule that rewrites CONVERT(VARCHAR(n), value, style).
# The value comes as H2 writes it as text, so a date gives only its date in style 120, as SQL Server's date type
# does. Text that isn't a date comes back unchanged, as SQL Server returns text converted to text, but for text that
# holds a date, which SQL Server returns unchanged and this writes in the style: a known difference. A type with no
# length is 30 characters long, as in SQL Server's CONVERT; CHAR pads to its length.
CREATE ALIAS IF NOT EXISTS AIRGAP_CONVERT_STYLE AS $$
String airgapConvertStyle(String value, int style, String type, String length) {
    if (value == null) {
        return null;
    }
    java.util.regex.Matcher parts = java.util.regex.Pattern.compile(
            "^(\\d{4})-(\\d{2})-(\\d{2})(?: (\\d{2}:\\d{2}:\\d{2}))?.*").matcher(value);
    String text = value;
    if (parts.matches()) {
        String y = parts.group(1);
        String m = parts.group(2);
        String d = parts.group(3);
        String mon = new String[] {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov",
            "Dec"}[Integer.parseInt(m) - 1];
        String time = parts.group(4);
        switch (style) {
            case 23: text = y + "-" + m + "-" + d; break;
            case 101: text = m + "/" + d + "/" + y; break;
            case 102: text = y + "." + m + "." + d; break;
            case 103: text = d + "/" + m + "/" + y; break;
            case 104: text = d + "." + m + "." + y; break;
            case 105: text = d + "-" + m + "-" + y; break;
            case 106: text = d + " " + mon + " " + y; break;
            case 107: text = mon + " " + d + ", " + y; break;
            case 110: text = m + "-" + d + "-" + y; break;
            case 111: text = y + "/" + m + "/" + d; break;
            case 112: text = y + m + d; break;
            case 120: text = y + "-" + m + "-" + d + (time == null ? "" : " " + time); break;
            default: return value;
        }
    }
    int size = length.isEmpty() ? 30 : Integer.parseInt(length);
    if (text.length() > size) {
        return text.substring(0, size);
    }
    StringBuilder padded = new StringBuilder(text);
    while (type.toUpperCase().endsWith("CHAR") && !type.toUpperCase().endsWith("VARCHAR") && padded.length() < size) {
        padded.append(' ');
    }
    return padded.toString();
}
$$
/
# LEN counts a text's characters but for trailing spaces, which SQL Server leaves out; H2's LEN counts them. The rule
# that rewrites LEN calls this.
CREATE ALIAS IF NOT EXISTS AIRGAP_LEN AS $$
Integer airgapLen(String text) {
    if (text == null) {
        return null;
    }
    int end = text.length();
    while (end > 0 && text.charAt(end - 1) == ' ') {
        end--;
    }
    return end;
}
$$
/
# PATINDEX(pattern, text) returns where a LIKE pattern first matches in the text, from 1, or 0. Its % and _ are any
# characters and any one character, and [...] a set as in LIKE. The pattern matches the text's end, as LIKE does, so
# a pattern found inside the text is written '%...%'. Case is ignored, as SQL Server's usual collation ignores it.
CREATE ALIAS IF NOT EXISTS PATINDEX AS $$
Integer patindex(String pattern, String text) {
    if (pattern == null || text == null) {
        return null;
    }
    int start = 0;
    while (start < pattern.length() && pattern.charAt(start) == '%') {
        start++;
    }
    StringBuilder regex = new StringBuilder();
    boolean inSet = false;
    for (char each : pattern.substring(start).toCharArray()) {
        if (inSet) {
            regex.append(each == ']' ? "]" : each == '\\' ? "\\\\" : String.valueOf(each));
            inSet = each != ']';
        } else if (each == '[') {
            regex.append('[');
            inSet = true;
        } else if (each == '%') {
            regex.append("(?s).*");
        } else if (each == '_') {
            regex.append("(?s).");
        } else {
            regex.append(java.util.regex.Pattern.quote(String.valueOf(each)));
        }
    }
    java.util.regex.Pattern compiled = java.util.regex.Pattern.compile(regex.toString(),
            java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE);
    for (int at = 0; at <= (start > 0 ? text.length() : 0); at++) {
        if (compiled.matcher(text.substring(at)).matches()) {
            return at + 1;
        }
    }
    return 0;
}
$$
/
# REPLICATE(text, n) repeats the text n times; for a negative n SQL Server returns NULL.
CREATE ALIAS IF NOT EXISTS REPLICATE AS $$
String replicate(String text, Integer times) {
    if (text == null || times == null || times < 0) {
        return null;
    }
    StringBuilder repeated = new StringBuilder();
    for (int each = 0; each < times; each++) {
        repeated.append(text);
    }
    return repeated.toString();
}
$$
/
CREATE ALIAS IF NOT EXISTS REVERSE AS $$
String reverse(String text) {
    return text == null ? null : new StringBuilder(text).reverse().toString();
}
$$
/
# STR(number, length, decimals) writes a number right-aligned in length characters (10 if not given) with the
# decimals given (0 if not given), rounded. Decimals that don't fit are dropped; a whole part that doesn't fit gives
# length asterisks.
CREATE ALIAS IF NOT EXISTS STR AS $$
String str(Double number, Integer... lengthAndDecimals) {
    if (number == null) {
        return null;
    }
    int length = lengthAndDecimals.length > 0 ? lengthAndDecimals[0] : 10;
    int decimals = Math.min(lengthAndDecimals.length > 1 ? lengthAndDecimals[1] : 0, 16);
    String whole = java.math.BigDecimal.valueOf(number).setScale(0, java.math.RoundingMode.HALF_UP).toPlainString();
    if (whole.length() > length) {
        StringBuilder stars = new StringBuilder();
        while (stars.length() < length) {
            stars.append('*');
        }
        return stars.toString();
    }
    int fits = Math.max(0, Math.min(decimals, length - whole.length() - 1));
    String text = java.math.BigDecimal.valueOf(number).setScale(fits, java.math.RoundingMode.HALF_UP).toPlainString();
    StringBuilder aligned = new StringBuilder();
    while (aligned.length() + text.length() < length) {
        aligned.append(' ');
    }
    return aligned.append(text).toString();
}
$$
/
# UNICODE returns the code of the text's first character; NCHAR the character with a code.
CREATE ALIAS IF NOT EXISTS UNICODE AS $$
Integer unicode(String text) {
    return text == null || text.isEmpty() ? null : text.codePointAt(0);
}
$$
/
CREATE ALIAS IF NOT EXISTS NCHAR AS $$
String nchar(Integer code) {
    return code == null ? null : new String(Character.toChars(code));
}
$$
/
# QUOTENAME(name, quote) puts a name in brackets, or in the quote given, doubling the closing quote inside it. For a
# name over 128 characters, or a quote SQL Server doesn't take, it returns NULL.
CREATE ALIAS IF NOT EXISTS QUOTENAME AS $$
String quotename(String name, String... quote) {
    String open = quote.length > 0 ? quote[0] : "[";
    if (name == null || open == null || name.length() > 128) {
        return null;
    }
    int kind = Math.max("[\"'(<{`".indexOf(open), "]\"')>}`".indexOf(open));
    if (open.length() != 1 || kind < 0) {
        return null;
    }
    String first = String.valueOf("[\"'(<{`".charAt(kind));
    String close = String.valueOf("]\"')>}`".charAt(kind));
    return first + name.replace(close, close + close) + close;
}
$$
/
CREATE ALIAS IF NOT EXISTS SQUARE AS $$
Double square(Double number) {
    return number == null ? null : number * number;
}
$$
/
