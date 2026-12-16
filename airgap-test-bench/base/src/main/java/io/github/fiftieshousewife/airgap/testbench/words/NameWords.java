package io.github.fiftieshousewife.airgap.testbench.words;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The words a name is made of, as every reader of a field's or a table's name splits it: at a capital after a small
 * letter or a digit, before the last capital of a run of capitals, and at anything not a letter or a digit, so
 * {@code createGLClosure}, {@code delivery_date} and {@code loan.termInMonths} split as a person reads them. Each
 * name is split once and kept: the explorer splits every field's name for each word of each failure it reads, and the
 * names a run meets are few.
 */
public final class NameWords {

    private static final Pattern BREAK = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])"
            + "|[^A-Za-z0-9]+");
    private static final int MOST_KEPT = 10_000;
    private static final Map<String, List<String>> WORDS = new ConcurrentHashMap<>();

    private NameWords() {
    }

    /**
     * @param name a name in any of the usual forms
     * @return its words as written, in order: {@code [create, GL, Closure]} for {@code createGLClosure}
     */
    public static List<String> of(final String name) {
        if (WORDS.size() > MOST_KEPT) {
            WORDS.clear();
        }
        return WORDS.computeIfAbsent(name, NameWords::split);
    }

    private static List<String> split(final String name) {
        return Collections.unmodifiableList(Arrays.stream(BREAK.split(name.trim()))
                .filter(word -> !word.isEmpty())
                .collect(Collectors.toList()));
    }

    /**
     * @param name a name in any of the usual forms
     * @return its words in small letters, with a space between: {@code "create gl closure"}
     */
    public static String spoken(final String name) {
        return String.join(" ", of(name)).toLowerCase(Locale.ROOT);
    }
}
