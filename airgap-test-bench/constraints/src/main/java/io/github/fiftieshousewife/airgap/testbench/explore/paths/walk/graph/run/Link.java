package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import java.util.ArrayList;
import java.util.List;

// A list built by adding to its front, shared by the lists made from it, so a run's branches copy nothing
final class Link<T> {

    final T head;
    final Link<T> rest;

    Link(final T head, final Link<T> rest) {
        this.head = head;
        this.rest = rest;
    }

    static int size(final Link<?> l) {
        int n = 0;
        for (Link<?> x = l; x != null; x = x.rest) {
            n++;
        }
        return n;
    }

    // The items, the front first
    static <T> List<T> toList(final Link<T> l) {
        final List<T> out = new ArrayList<>();
        for (Link<T> x = l; x != null; x = x.rest) {
            out.add(x.head);
        }
        return out;
    }
}
