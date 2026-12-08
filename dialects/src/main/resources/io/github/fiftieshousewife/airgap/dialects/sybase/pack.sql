# Run on each new stand-in database: what Sybase ASE has and H2 lacks. Each statement ends with a line holding only /.
# Each function returns what ASE returns, and NULL for a NULL argument. Found by the function census.
# getutcdate() returns the time in UTC, with no zone. H2 has no such function, and casting CURRENT_TIMESTAMP AT TIME
# ZONE 'UTC' gives the local time back, so this reads Java's clock in UTC.
CREATE ALIAS IF NOT EXISTS GETUTCDATE AS $$
java.time.LocalDateTime getutcdate() {
    return java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
}
$$
/
# A date as text in one of convert's styles, for the rule that rewrites convert(varchar(n), value, style).
# Text that isn't a date comes back unchanged, as ASE returns text converted to text, but for text that holds a date,
# which ASE returns unchanged and this writes in the style: a known difference. A type with no length is 30
# characters long, as in ASE's convert; char pads to its length.
CREATE ALIAS IF NOT EXISTS AIRGAP_CONVERT_STYLE AS $$
String airgapConvertStyle(String value, int style, String type, String length) {
    if (value == null) {
        return null;
    }
    java.util.regex.Matcher parts = java.util.regex.Pattern.compile(
            "^(\\d{4})-(\\d{2})-(\\d{2}).*").matcher(value);
    String text = value;
    if (parts.matches()) {
        String y = parts.group(1);
        String m = parts.group(2);
        String d = parts.group(3);
        String mon = new String[] {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov",
            "Dec"}[Integer.parseInt(m) - 1];
        switch (style) {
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
# patindex(pattern, text) returns where a LIKE pattern first matches in the text, from 1, or 0. Its % and _ are any
# characters and any one character, and [...] a set as in LIKE. The pattern matches the text's end, as LIKE does, so
# a pattern found inside the text is written '%...%'. Case counts, as in ASE's default sort order.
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
    java.util.regex.Pattern compiled = java.util.regex.Pattern.compile(regex.toString());
    for (int at = 0; at <= (start > 0 ? text.length() : 0); at++) {
        if (compiled.matcher(text.substring(at)).matches()) {
            return at + 1;
        }
    }
    return 0;
}
$$
/
# replicate(text, n) repeats the text n times. ASE returns NULL for a negative or zero n, as it returns NULL for any
# text function's empty result.
CREATE ALIAS IF NOT EXISTS REPLICATE AS $$
String replicate(String text, Integer times) {
    if (text == null || text.isEmpty() || times == null || times <= 0) {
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
# str(number, length, decimals) writes a number right-aligned in length characters (10 if not given) with the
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
# stuff(text, start, length, added) puts the added text in place of length characters from start. For a start of 0 or
# past the text's end, or a negative length, ASE returns NULL; a NULL added text only deletes.
CREATE ALIAS IF NOT EXISTS STUFF AS $$
String stuff(String text, Integer start, Integer length, String added) {
    if (text == null || start == null || length == null || start < 1 || start > text.length() || length < 0) {
        return null;
    }
    String result = text.substring(0, start - 1) + (added == null ? "" : added)
            + text.substring(Math.min(text.length(), start - 1 + length));
    return result.isEmpty() ? null : result;
}
$$
/
# str_replace(text, found, put) puts the put text in place of each found one; a NULL put text deletes them. ASE
# returns NULL for an empty result.
CREATE ALIAS IF NOT EXISTS STR_REPLACE AS $$
String strReplace(String text, String found, String put) {
    if (text == null || found == null) {
        return text == null || text.isEmpty() ? null : text;
    }
    String result = found.isEmpty() ? text : text.replace(found, put == null ? "" : put);
    return result.isEmpty() ? null : result;
}
$$
/
CREATE ALIAS IF NOT EXISTS SQUARE AS $$
Double square(Double number) {
    return number == null ? null : number * number;
}
$$
/
# hextoint('0x1f') reads hexadecimal text, with or without 0x, as an int; inttohex(31) writes an int as eight
# hexadecimal digits in capitals, 0000001F.
CREATE ALIAS IF NOT EXISTS HEXTOINT AS $$
Integer hextoint(String hex) {
    if (hex == null) {
        return null;
    }
    String digits = hex.trim().toLowerCase().startsWith("0x") ? hex.trim().substring(2) : hex.trim();
    return (int) Long.parseLong(digits, 16);
}
$$
/
CREATE ALIAS IF NOT EXISTS INTTOHEX AS $$
String inttohex(Integer number) {
    return number == null ? null : String.format("%08X", number);
}
$$
/
