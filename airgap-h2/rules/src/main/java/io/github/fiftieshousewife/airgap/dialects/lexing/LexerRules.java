package io.github.fiftieshousewife.airgap.dialects.lexing;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * How one dialect writes literals, from its {@code lexer.properties}: whether it has dollar-quoted strings
 * ({@code $tag$...$tag$}), the prefixes of strings whose backslashes escape ({@code E'...'}), whether every string's
 * backslashes escape and double quotes make a string, not a name (MySQL's), whether {@code #} begins a comment, the
 * type names whose sizes in parentheses are kept, not taken for values ({@code varchar(20)}), and the type names that
 * make the string after them a typed literal ({@code INTERVAL '1 day'}).
 */
public final class LexerRules {

    private static final Pattern PLAIN = Pattern.compile("[a-z0-9-]+");
    private static final String RESOURCES = "/io/github/fiftieshousewife/airgap/dialects/";

    private final boolean dollarQuotes;
    private final boolean hashComments;
    private final boolean backslashStrings;
    private final boolean doubleQuotedStrings;
    private final Set<String> escapePrefixes;
    private final Set<String> sizedTypes;
    private final Set<String> typedLiterals;

    private LexerRules(final Properties rules) {
        this.dollarQuotes = Boolean.parseBoolean(rules.getProperty("dollar_quotes", "false"));
        this.hashComments = Boolean.parseBoolean(rules.getProperty("hash_comments", "false"));
        this.backslashStrings = Boolean.parseBoolean(rules.getProperty("backslash_strings", "false"));
        this.doubleQuotedStrings = Boolean.parseBoolean(rules.getProperty("double_quoted_strings", "false"));
        this.escapePrefixes = names(rules.getProperty("escape_prefixes", ""));
        this.sizedTypes = names(rules.getProperty("sized_types", ""));
        this.typedLiterals = names(rules.getProperty("typed_literals", ""));
    }

    /**
     * @param dialect the dialect's name: {@code postgresql}, {@code h2}
     * @return its rules, or null if it has none, so its statements can't be shaped
     * @throws IOException if they can't be read
     */
    public static LexerRules named(final String dialect) throws IOException {
        if (!PLAIN.matcher(dialect).matches()) {
            return null;
        }
        try (InputStream in = LexerRules.class.getResourceAsStream(RESOURCES + dialect + "/lexer.properties")) {
            if (in == null) {
                return null;
            }
            final Properties rules = new Properties();
            rules.load(in);
            return new LexerRules(rules);
        }
    }

    private static Set<String> names(final String list) {
        final Set<String> names = new HashSet<>();
        Arrays.stream(list.split(",")).map(name -> name.trim().toLowerCase(Locale.ROOT))
                .filter(name -> !name.isEmpty()).forEach(names::add);
        return names;
    }

    boolean hasDollarQuotes() {
        return dollarQuotes;
    }

    boolean hasHashComments() {
        return hashComments;
    }

    boolean hasBackslashStrings() {
        return backslashStrings;
    }

    boolean hasDoubleQuotedStrings() {
        return doubleQuotedStrings;
    }

    boolean escapes(final String prefix) {
        return escapePrefixes.contains(prefix.toLowerCase(Locale.ROOT));
    }

    boolean isSized(final String type) {
        return sizedTypes.contains(type.toLowerCase(Locale.ROOT));
    }

    boolean isTypedLiteral(final String type) {
        return typedLiterals.contains(type.toLowerCase(Locale.ROOT));
    }
}
