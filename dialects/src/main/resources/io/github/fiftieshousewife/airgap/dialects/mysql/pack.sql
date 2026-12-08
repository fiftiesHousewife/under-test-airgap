# Run on each new stand-in database: what MySQL has and H2's MySQL mode lacks. Each statement ends with a line holding
# only /. Text is compared as MySQL's default collation compares it, ignoring case, where a function compares.
# UTC_TIMESTAMP: the time now in UTC, to the second. Found by the function census.
CREATE ALIAS IF NOT EXISTS UTC_TIMESTAMP AS $$
java.time.LocalDateTime utcTimestamp() {
    return java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).withNano(0);
}
$$
/
# DATE_FORMAT: the date written by MySQL's % specifiers, names in English. The week specifiers %U, %u, %V, %v, %X and
# %x depend on MySQL's week modes, so they are refused rather than guessed. Found by the function census.
CREATE ALIAS IF NOT EXISTS DATE_FORMAT AS $$
String dateFormat(java.time.LocalDateTime time, String format) {
    if (time == null || format == null) {
        return null;
    }
    java.util.Locale english = java.util.Locale.ENGLISH;
    int hour12 = time.getHour() % 12 == 0 ? 12 : time.getHour() % 12;
    int day = time.getDayOfMonth();
    String suffix = day / 10 == 1 ? "th" : day % 10 == 1 ? "st" : day % 10 == 2 ? "nd" : day % 10 == 3 ? "rd" : "th";
    StringBuilder out = new StringBuilder();
    for (int at = 0; at < format.length(); at++) {
        char each = format.charAt(at);
        if (each != '%' || at + 1 == format.length()) {
            out.append(each);
            continue;
        }
        char specifier = format.charAt(++at);
        switch (specifier) {
            case 'a': out.append(time.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, english)); break;
            case 'b': out.append(time.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, english)); break;
            case 'c': out.append(time.getMonthValue()); break;
            case 'D': out.append(day).append(suffix); break;
            case 'd': out.append(String.format("%02d", day)); break;
            case 'e': out.append(day); break;
            case 'f': out.append(String.format("%06d", time.getNano() / 1000)); break;
            case 'H': out.append(String.format("%02d", time.getHour())); break;
            case 'h': case 'I': out.append(String.format("%02d", hour12)); break;
            case 'i': out.append(String.format("%02d", time.getMinute())); break;
            case 'j': out.append(String.format("%03d", time.getDayOfYear())); break;
            case 'k': out.append(time.getHour()); break;
            case 'l': out.append(hour12); break;
            case 'M': out.append(time.getMonth().getDisplayName(java.time.format.TextStyle.FULL, english)); break;
            case 'm': out.append(String.format("%02d", time.getMonthValue())); break;
            case 'p': out.append(time.getHour() < 12 ? "AM" : "PM"); break;
            case 'r': out.append(String.format("%02d:%02d:%02d %s", hour12, time.getMinute(), time.getSecond(),
                    time.getHour() < 12 ? "AM" : "PM")); break;
            case 'S': case 's': out.append(String.format("%02d", time.getSecond())); break;
            case 'T': out.append(String.format("%02d:%02d:%02d", time.getHour(), time.getMinute(), time.getSecond()));
                break;
            case 'W': out.append(time.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, english)); break;
            case 'w': out.append(time.getDayOfWeek().getValue() % 7); break;
            case 'Y': out.append(String.format("%04d", time.getYear())); break;
            case 'y': out.append(String.format("%02d", time.getYear() % 100)); break;
            case 'U': case 'u': case 'V': case 'v': case 'X': case 'x':
                throw new IllegalArgumentException("DATE_FORMAT's week specifier %" + specifier + " isn't supported");
            default: out.append(specifier);
        }
    }
    return out.toString();
}
$$
/
# AIRGAP_DATE_ADD: the date moved by a number of a unit, which the rewrites send DATE_ADD and DATE_SUB here as, since
# H2 can't take MySQL's INTERVAL 1 DAY in them. A month or more lands on the month's last day if the day isn't in it,
# as MySQL does. The result is always a date and time.
CREATE ALIAS IF NOT EXISTS AIRGAP_DATE_ADD AS $$
java.time.LocalDateTime dateAdd(java.time.LocalDateTime time, Long amount, String unit) {
    if (time == null || amount == null || unit == null) {
        return null;
    }
    String name = unit.toUpperCase(java.util.Locale.ROOT);
    if ("MICROSECOND".equals(name)) {
        return time.plusNanos(amount * 1000);
    } else if ("SECOND".equals(name)) {
        return time.plusSeconds(amount);
    } else if ("MINUTE".equals(name)) {
        return time.plusMinutes(amount);
    } else if ("HOUR".equals(name)) {
        return time.plusHours(amount);
    } else if ("DAY".equals(name)) {
        return time.plusDays(amount);
    } else if ("WEEK".equals(name)) {
        return time.plusWeeks(amount);
    } else if ("MONTH".equals(name)) {
        return time.plusMonths(amount);
    } else if ("QUARTER".equals(name)) {
        return time.plusMonths(amount * 3);
    } else if ("YEAR".equals(name)) {
        return time.plusYears(amount);
    }
    throw new IllegalArgumentException("not a unit DATE_ADD takes here: " + unit);
}
$$
/
# WEEKDAY: the day of the week, Monday 0 to Sunday 6. Found by the function census.
CREATE ALIAS IF NOT EXISTS WEEKDAY AS $$
Integer weekday(java.time.LocalDate date) {
    return date == null ? null : date.getDayOfWeek().getValue() - 1;
}
$$
/
# TO_DAYS: the days since year 0, as MySQL counts them: 719528 on 1 January 1970. Found by the function census.
CREATE ALIAS IF NOT EXISTS TO_DAYS AS $$
Long toDays(java.time.LocalDate date) {
    return date == null ? null : date.toEpochDay() + 719528;
}
$$
/
# SEC_TO_TIME: a number of seconds as hours, minutes and seconds, hours past 24 and a minus sign kept, as MySQL's TIME
# keeps them. Found by the function census.
CREATE ALIAS IF NOT EXISTS SEC_TO_TIME AS $$
String secToTime(Long seconds) {
    if (seconds == null) {
        return null;
    }
    long all = Math.abs(seconds);
    return String.format("%s%02d:%02d:%02d", seconds < 0 ? "-" : "", all / 3600, all / 60 % 60, all % 60);
}
$$
/
# TIME_TO_SEC: a time's seconds since midnight, or a duration's, its hours past 24 and a minus sign kept, as
# SEC_TO_TIME writes it. A date and time counts from its own midnight. Found by the function census.
CREATE ALIAS IF NOT EXISTS TIME_TO_SEC AS $$
Long timeToSec(String time) {
    if (time == null) {
        return null;
    }
    String text = time.trim();
    text = text.substring(text.lastIndexOf(' ') + 1);
    boolean negative = text.startsWith("-");
    String[] parts = (negative ? text.substring(1) : text).split(":");
    long seconds = 0;
    for (int at = 0; at < 3; at++) {
        seconds = seconds * 60 + (at < parts.length ? (long) Double.parseDouble(parts[at]) : 0);
    }
    return negative ? -seconds : seconds;
}
$$
/
# SUBSTRING_INDEX: the text before the count'th delimiter, or after it counting from the end when the count is
# negative; all of it if there are fewer. Found by the function census.
CREATE ALIAS IF NOT EXISTS SUBSTRING_INDEX AS $$
String substringIndex(String text, String delimiter, Integer count) {
    if (text == null || delimiter == null || count == null) {
        return null;
    }
    if (count == 0 || delimiter.isEmpty()) {
        return "";
    }
    int at = count > 0 ? -delimiter.length() : text.length() + delimiter.length();
    for (int found = 0; found < Math.abs(count); found++) {
        at = count > 0 ? text.indexOf(delimiter, at + delimiter.length())
                : text.lastIndexOf(delimiter, at - delimiter.length());
        if (at < 0) {
            return text;
        }
    }
    return count > 0 ? text.substring(0, at) : text.substring(at + delimiter.length());
}
$$
/
CREATE ALIAS IF NOT EXISTS REVERSE AS $$
String reverse(String text) {
    return text == null ? null : new StringBuilder(text).reverse().toString();
}
$$
/
# FIND_IN_SET: where the text is in a list written with commas, counted from 1, or 0 if it isn't. Found by the
# function census.
CREATE ALIAS IF NOT EXISTS FIND_IN_SET AS $$
Integer findInSet(String text, String list) {
    if (text == null || list == null) {
        return null;
    }
    if (list.isEmpty()) {
        return 0;
    }
    String[] items = list.split(",", -1);
    for (int at = 0; at < items.length; at++) {
        if (items[at].equalsIgnoreCase(text)) {
            return at + 1;
        }
    }
    return 0;
}
$$
/
# FIELD: where the first value is among the rest, counted from 1, or 0 if it isn't or is null. Found by the function
# census.
CREATE ALIAS IF NOT EXISTS FIELD AS $$
Integer field(String value, String... list) {
    for (int at = 0; value != null && at < list.length; at++) {
        if (value.equalsIgnoreCase(list[at])) {
            return at + 1;
        }
    }
    return 0;
}
$$
/
# ELT: the n'th of the values after the first, or null if there is none. Found by the function census.
CREATE ALIAS IF NOT EXISTS ELT AS $$
String elt(Integer index, String... list) {
    return index == null || index < 1 || index > list.length ? null : list[index - 1];
}
$$
/
# ORD: the first character's code, its UTF-8 bytes read as one number, as MySQL reads a utf8mb4 character. Found by
# the function census.
CREATE ALIAS IF NOT EXISTS ORD AS $$
Long ord(String text) {
    if (text == null) {
        return null;
    }
    long code = 0;
    if (!text.isEmpty()) {
        for (byte each : new String(Character.toChars(text.codePointAt(0)))
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
            code = code * 256 + (each & 0xff);
        }
    }
    return code;
}
$$
/
# MD5, SHA1 and SHA2: the text's digest in small hexadecimal letters. SHA2 takes 224, 256, 384, 512, or 0 for 256,
# and gives null for any other length. Found by the function census.
CREATE ALIAS IF NOT EXISTS MD5 AS $$
String md5(String text) throws java.security.NoSuchAlgorithmException {
    if (text == null) {
        return null;
    }
    byte[] digest = java.security.MessageDigest.getInstance("MD5")
            .digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    return String.format("%032x", new java.math.BigInteger(1, digest));
}
$$
/
CREATE ALIAS IF NOT EXISTS SHA1 AS $$
String sha1(String text) throws java.security.NoSuchAlgorithmException {
    if (text == null) {
        return null;
    }
    byte[] digest = java.security.MessageDigest.getInstance("SHA-1")
            .digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    return String.format("%040x", new java.math.BigInteger(1, digest));
}
$$
/
CREATE ALIAS IF NOT EXISTS SHA2 AS $$
String sha2(String text, Integer bits) throws java.security.NoSuchAlgorithmException {
    if (text == null || bits == null) {
        return null;
    }
    int length = bits == 0 ? 256 : bits;
    if (length != 224 && length != 256 && length != 384 && length != 512) {
        return null;
    }
    byte[] digest = java.security.MessageDigest.getInstance("SHA-" + length)
            .digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    return String.format("%0" + length / 4 + "x", new java.math.BigInteger(1, digest));
}
$$
/
# ISNULL: 1 if the value is null, otherwise 0. Found by the function census.
CREATE ALIAS IF NOT EXISTS ISNULL AS $$
Integer isnull(String value) {
    return value == null ? 1 : 0;
}
$$
/
