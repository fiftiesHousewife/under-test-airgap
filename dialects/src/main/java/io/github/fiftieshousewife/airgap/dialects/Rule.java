package io.github.fiftieshousewife.airgap.dialects;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One rewrite: a regular expression and its replacement, as {@link Matcher#replaceAll} takes it, where
 * {@code {lower $N}} is group N lower-cased. Applied to every statement, outside its quoted strings, which may be data
 * (an application storing SQL as text); or, with an H2 error code, only to a statement H2 rejected with that error,
 * which is then tried once more, strings and all, since such a rule may be about one.
 */
public final class Rule {

    private static final Pattern LOWER = Pattern.compile("\\{lower \\$(\\d+)\\}");
    private static final Pattern ON_ERROR = Pattern.compile("^\\[on (\\d+)\\]\\s*(.*)$");
    private static final String ARROW = " => ";

    private final Pattern pattern;
    private final String replacement;
    private final boolean lowers;
    private final int onError;
    private final String line;

    private Rule(final Pattern pattern, final int onError, final String line) {
        this.pattern = pattern;
        this.replacement = line.substring(line.indexOf(ARROW) + ARROW.length());
        this.lowers = LOWER.matcher(replacement).find();
        this.onError = onError;
        this.line = line;
    }

    /**
     * @param line {@code <regular expression> => <replacement>}, begun {@code [on <H2 error code>]} for a rule applied
     *     only after that error
     * @return the rule, or null for a line that isn't one (blank, or a comment begun {@code #})
     */
    public static Rule parse(final String line) {
        final int arrow = line.indexOf(ARROW);
        if (line.startsWith("#") || arrow <= 0) {
            return null;
        }
        final String expression = line.substring(0, arrow);
        final Matcher on = ON_ERROR.matcher(expression);
        if (on.matches()) {
            return new Rule(Pattern.compile(on.group(2)), Integer.parseInt(on.group(1)), line);
        }
        return new Rule(Pattern.compile(expression), 0, line);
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
        if (onError != 0) {
            return replaced(sql);
        }
        final Strings strings = Strings.hidden(sql);
        return strings.restored(replaced(strings.getText()));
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
