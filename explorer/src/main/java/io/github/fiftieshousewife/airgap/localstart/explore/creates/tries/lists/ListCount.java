package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lists;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The lists a failure says must hold a count of items, by the list's path, with the count. A sentence such as "must
// contain exactly 6 allocation rules" sets the count of the list holding the field its words after the count spell,
// as the end of the field's name, one or many: allocationRule, or paymentAllocationRule. Of several such fields, the
// one whose path holds most of the sentence's other words, the first of those alike
final class ListCount {

    private static final Pattern COUNT = Pattern.compile("(?:exactly|at least|a minimum of|no fewer than) (\\d{1,3})"
            + " ([A-Za-z]+(?: [A-Za-z]+){0,3})", Pattern.CASE_INSENSITIVE);

    private ListCount() {
    }

    static Map<String, Integer> of(final String text, final Collection<String> names) {
        final Map<String, Integer> counts = new LinkedHashMap<>();
        final Matcher found = COUNT.matcher(text);
        while (found.find()) {
            final int count = Integer.parseInt(found.group(1));
            names.stream().filter(name -> name.contains(".") && spells(found.group(2), name))
                    .max(Comparator.comparingLong(name -> wordsHeld(text, name)))
                    .ifPresent(name -> counts.putIfAbsent(name.substring(0, name.lastIndexOf('.')), count));
        }
        return counts;
    }

    // How many of the sentence's words of four letters or more the field's path holds, as "each provided payment
    // allocation" holds payment, which of two allocation lists' paths only the payment one holds
    private static long wordsHeld(final String text, final String name) {
        final String path = name.toLowerCase(Locale.ROOT);
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z]+")).filter(word -> word.length() > 3)
                .distinct().filter(path::contains).count();
    }

    // Whether some leading run of the words, joined and in one, ends the last part of the field's name
    private static boolean spells(final String words, final String name) {
        final String last = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        final String[] each = words.toLowerCase(Locale.ROOT).split(" ");
        final StringBuilder joined = new StringBuilder();
        for (final String word : each) {
            joined.append(word);
            final String all = joined.toString();
            final String one = all.endsWith("s") ? all.substring(0, all.length() - 1) : all;
            if (last.endsWith(one) && one.length() > 2) {
                return true;
            }
        }
        return false;
    }
}
