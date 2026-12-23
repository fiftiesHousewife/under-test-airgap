package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

// Which of two throws came later in the code, by their stacks, each innermost frame first, as a.b.C.method:12: lined
// up where the most frames, from the outermost the agent kept inward, are the same, as the agent keeps only the
// innermost frames and a framework's frames repeat; then in the first frame they part at, the one that went on from a
// later line of the same method. Undecided where they part in two methods, where one stack holds the other, or where
// they share no outermost frame
final class ThrowOrder {

    private ThrowOrder() {
    }

    // Above zero where the first came later, below where it came earlier, zero where the stacks don't say
    static int compare(final List<String> first, final List<String> second) {
        final int shift = IntStream.range(1 - first.size(), second.size())
                .boxed()
                .max(Comparator.comparingInt(d -> fit(first, second, d)))
                .orElse(0);
        if (fit(first, second, shift) == 0) {
            return 0;
        }
        final int a = parting(first, second, shift);
        return a < 0 || a + shift < 0 ? 0 : order(first.get(a), second.get(a + shift));
    }

    // How well the stacks line up so: two for each frame the same, one more where they part in the same method
    private static int fit(final List<String> first, final List<String> second, final int shift) {
        final int a = parting(first, second, shift);
        final int same = outermost(first, second, shift) - a;
        final boolean inOneMethod = a >= 0 && a + shift >= 0
                && method(first.get(a)).equals(method(second.get(a + shift)));
        return 2 * same + (inOneMethod ? 1 : 0);
    }

    // The first frame of the first stack, from the outermost both hold inward, that differs from the second's, the
    // second's frame i + shift lined up with the first's frame i
    private static int parting(final List<String> first, final List<String> second, final int shift) {
        int i = outermost(first, second, shift);
        while (i >= 0 && i + shift >= 0 && first.get(i).equals(second.get(i + shift))) {
            i--;
        }
        return i;
    }

    private static int outermost(final List<String> first, final List<String> second, final int shift) {
        return Math.min(first.size() - 1, second.size() - 1 - shift);
    }

    private static int order(final String a, final String b) {
        return !a.equals(b) && method(a).equals(method(b)) ? Integer.compare(line(a), line(b)) : 0;
    }

    private static String method(final String frame) {
        final int colon = frame.lastIndexOf(':');
        return colon < 0 ? frame : frame.substring(0, colon);
    }

    private static int line(final String frame) {
        final int colon = frame.lastIndexOf(':');
        try {
            return colon < 0 ? -1 : Integer.parseInt(frame.substring(colon + 1));
        } catch (final NumberFormatException e) {
            return -1;
        }
    }
}
