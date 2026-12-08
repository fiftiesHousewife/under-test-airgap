package io.github.fiftieshousewife.airgap.dialects;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One rewrite: a regular expression and its replacement, as {@link Matcher#replaceAll} takes it, where
 * {@code {lower $N}} is group N lower-cased. Applied to every statement, or, with an H2 error code, only to a
 * statement H2 rejected with that error, which is then tried again. Either way it is applied outside the statement's
 * quoted strings, which may be data (an application storing SQL as text); only a rule for an error whose expression
 * names a quote, as one about a string does, sees them. A rule marked {@code [repeat]}
 * is applied again to what it made, until that no longer changes, for a match that can hide the next one, such as two
 * joins where the first match takes in the second's table.
 */
public final class Rule {

    private static final Pattern LOWER = Pattern.compile("\\{lower \\$(\\d+)\\}");
    private static final Pattern MARKED = Pattern.compile("^(?:\\[on (\\d+)\\]\\s*)?(\\[repeat\\]\\s*)?(.*)$");
    private static final int MOST_PASSES = 10;
    private static final String ARROW = " => ";

    private final Pattern pattern;
    private final String replacement;
    private final boolean lowers;
    private final int onError;
    private final boolean repeats;
    private final boolean seesStrings;
    private final String line;

    // The rule from its expression's parts, as MARKED found them, and its whole line
    private Rule(final Matcher marked, final String line) {
        this.pattern = Pattern.compile(marked.group(3));
        this.replacement = line.substring(line.indexOf(ARROW) + ARROW.length());
        this.lowers = LOWER.matcher(replacement).find();
        this.onError = marked.group(1) == null ? 0 : Integer.parseInt(marked.group(1));
        this.repeats = marked.group(2) != null;
        this.seesStrings = marked.group(3).indexOf('\'') >= 0;
        this.line = line;
    }

    /**
     * @param line {@code <regular expression> => <replacement>}, begun {@code [on <H2 error code>]} for a rule applied
     *     only after that error, then {@code [repeat]} for one applied until what it makes no longer changes
     * @return the rule, or null for a line that isn't one (blank, or a comment begun {@code #})
     */
    public static Rule parse(final String line) {
        final int arrow = line.indexOf(ARROW);
        if (line.startsWith("#") || arrow <= 0) {
            return null;
        }
        final Matcher marked = MARKED.matcher(line.substring(0, arrow));
        if (!marked.matches()) {
            throw new IllegalArgumentException("not a rule: " + line);
        }
        return new Rule(marked, line);
    }

    /** @return what it replaces what it finds with, as {@link Matcher#replaceAll} takes it */
    public String getReplacement() {
        return replacement;
    }

    /** @return the rule as it was written */
    @Override
    public String toString() {
        return line;
    }

    /** @return the H2 error code it is applied after, or 0 for a rule applied to every statement */
    public int getOnError() {
        return onError;
    }

    /**
     * @param sql a statement
     * @return the statement with every match replaced
     */
    public String applyTo(final String sql) {
        if (onError != 0 && seesStrings) {
            return repeated(sql);
        }
        final Strings strings = Strings.hidden(sql);
        return strings.restored(repeated(strings.getText()));
    }

    // Replaced once, or, for a rule marked [repeat], again until nothing changes, at most MOST_PASSES times
    private String repeated(final String sql) {
        String before = sql;
        String after = replaced(sql);
        for (int pass = 1; repeats && pass < MOST_PASSES && !after.equals(before); pass++) {
            before = after;
            after = replaced(after);
        }
        return after;
    }

    private String replaced(final String sql) {
        final Matcher match = pattern.matcher(sql);
        final StringBuffer out = new StringBuffer();
        while (match.find()) {
            match.appendReplacement(out, lowers ? lowered(match) : replacement);
        }
        match.appendTail(out);
        return out.toString();
    }

    // The replacement with each {lower $N} filled in, the rest left for appendReplacement
    private String lowered(final Matcher match) {
        final Matcher lower = LOWER.matcher(replacement);
        final StringBuffer filled = new StringBuffer();
        while (lower.find()) {
            final String group = match.group(Integer.parseInt(lower.group(1)));
            lower.appendReplacement(filled, Matcher.quoteReplacement(
                    Matcher.quoteReplacement(group == null ? "" : group.toLowerCase(Locale.ROOT))));
        }
        lower.appendTail(filled);
        return filled.toString();
    }
}
