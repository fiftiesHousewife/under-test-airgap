package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

// A sequence an application takes values from, in Oracle's and H2's form (orders_seq.nextval) or the standard one
// (NEXT VALUE FOR orders_seq). Postgres's nextval('orders_seq') names it in a string, which a statement's shape has
// replaced with a placeholder, so it isn't found.
public final class Sequences {

    private static final Pattern BETWEEN_WORDS = Pattern.compile("[^\\w$#.]++");
    private static final List<String> CALLS = Arrays.asList(".nextval", ".currval");

    private Sequences() {
    }

    /**
     * @param recorded the SQL an application was recorded sending
     * @return the sequences it takes values from, by name, in lower case
     */
    public static Set<String> in(final Recorded recorded) {
        final Set<String> found = new TreeSet<>();
        recorded.getStatements().values().forEach(statement -> found.addAll(namedIn(statement.getSql())));
        return found;
    }

    private static Set<String> namedIn(final String sql) {
        final List<String> words = Arrays.asList(BETWEEN_WORDS.split(sql.toLowerCase(Locale.ROOT)));
        final Set<String> named = new TreeSet<>();
        for (int at = 0; at < words.size(); at++) {
            final String word = words.get(at);
            CALLS.stream().filter(call -> word.endsWith(call) && word.length() > call.length())
                    .forEach(call -> named.add(word.substring(0, word.length() - call.length())));
            if (isNextValueFor(words, at)) {
                named.add(words.get(at + 3));
            }
        }
        return named;
    }

    private static boolean isNextValueFor(final List<String> words, final int at) {
        return at + 3 < words.size() && "next".equals(words.get(at)) && "value".equals(words.get(at + 1))
                && "for".equals(words.get(at + 2));
    }
}
