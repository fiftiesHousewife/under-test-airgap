package io.github.fiftieshousewife.airgap.agent.readonly;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Whether a statement's text only reads: its first word, past comments and opening brackets, starts a query. A query
// that writes as well (SELECT ... INTO, a WITH holding an INSERT, UPDATE, DELETE or MERGE) does not count, nor does a
// procedure call or a block, whose code may write. Where it is unsure, it counts the statement as one that writes
final class QueryText {

    private static final Pattern FIRST_WORD = Pattern.compile(
            "\\A(?:\\s+|--[^\\n]*(?:\\n|\\z)|/\\*.*?\\*/|\\()*([A-Za-z]+)", Pattern.DOTALL);
    private static final Set<String> READING = new HashSet<>(Arrays.asList("SELECT", "WITH", "VALUES", "TABLE",
            "SHOW", "EXPLAIN", "DESCRIBE"));
    private static final Pattern WRITING = Pattern.compile("\\b(INTO|INSERT|UPDATE|DELETE|MERGE)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern LOCKING = Pattern.compile("\\bFOR\\s+UPDATE\\b", Pattern.CASE_INSENSITIVE);

    private QueryText() {
    }

    static boolean isQuery(final String sql) {
        return sql == null || READING.contains(firstWord(sql)) && !WRITING.matcher(withoutLocking(sql)).find();
    }

    static String firstWord(final String sql) {
        final Matcher m = FIRST_WORD.matcher(sql);
        return m.find() ? m.group(1).toUpperCase(Locale.ROOT) : "";
    }

    // A query that locks the rows it reads, with FOR UPDATE, still only reads
    private static String withoutLocking(final String sql) {
        return LOCKING.matcher(sql).replaceAll(" ");
    }
}
