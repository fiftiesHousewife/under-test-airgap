package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import lombok.Value;

/** A catch block around a node: the type it catches, null for one that catches all, and the node it goes on to. */
@Value
public class Catch {
    String type;
    int to;

    /**
     * @param catches whether a block for the first type, null for all, catches the second
     * @return the first of the node's catch blocks that catches the type thrown, if any does
     */
    public static Optional<Catch> taking(final Node n, final String thrown,
            final BiPredicate<String, String> catches) {
        final List<Catch> around = n.getCatches();
        return around.stream()
                .filter(c -> catches.test(c.getType(), thrown))
                .findFirst();
    }
}
