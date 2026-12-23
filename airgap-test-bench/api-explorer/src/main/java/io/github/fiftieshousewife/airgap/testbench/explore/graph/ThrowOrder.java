package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import java.util.List;
import java.util.OptionalInt;
import java.util.stream.IntStream;

// Which of two throws came later in the code, by their stacks, each innermost frame first, as a.b.C.method:12: from
// the outermost method both stacks hold, as the agent keeps only the innermost frames, the frames they share, then in
// the first method they part in, the one that went on from a later line. Undecided where they part in two methods,
// where one stack holds the other, or where they share no method
final class ThrowOrder {

    private ThrowOrder() {
    }

    // Above zero where the first came later, below where it came earlier, zero where the stacks don't say
    static int compare(final List<String> first, final List<String> second) {
        final OptionalInt outer = outermostShared(first, second);
        if (!outer.isPresent()) {
            return 0;
        }
        final String method = method(first.get(outer.getAsInt()));
        int a = outer.getAsInt();
        int b = IntStream.range(0, second.size())
                .filter(j -> method(second.get(j)).equals(method))
                .max()
                .getAsInt();
        while (a > 0 && b > 0 && first.get(a).equals(second.get(b))) {
            a--;
            b--;
        }
        return order(first.get(a), second.get(b));
    }

    // The outermost frame of the first stack whose method the second holds too
    private static OptionalInt outermostShared(final List<String> first, final List<String> second) {
        return IntStream.range(0, first.size())
                .filter(i -> second.stream().anyMatch(f -> method(f).equals(method(first.get(i)))))
                .max();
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
