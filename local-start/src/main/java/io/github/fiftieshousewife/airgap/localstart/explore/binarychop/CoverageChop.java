package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// One route's coverage chop, from its first 2xx: the optional items that try didn't send, each sent in a group with the
// fields of a 2xx, so each field's column is found. The first try sends every item. A 400 naming a field drops the
// items holding one, and the next try sends every item left. A 400 naming none marks its group failing and sends its
// first half; a 2xx to that half leaves the rest failing, which is halved in turn without being sent whole, as delta
// debugging does; an item sent alone and rejected is dropped. Any other response sends the group again, as a row it
// needed may since have been made
final class CoverageChop {

    private static final int BAD_REQUEST = 400;
    private final List<List<String>> left;
    private final List<List<String>> rejected = new ArrayList<>();
    private List<List<String>> trying = Collections.emptyList();
    private int size;
    private int failing;

    CoverageChop(final List<List<String>> items) {
        this.left = new ArrayList<>(items);
        this.size = left.size();
    }

    boolean isOn() {
        return !left.isEmpty();
    }

    List<String> adding() {
        if (trying.isEmpty() && isOn()) {
            trying = new ArrayList<>(left.subList(0, Math.min(size, left.size())));
        }
        return trying.stream().flatMap(List::stream).collect(Collectors.toList());
    }

    void after(final int status, final Predicate<String> faulted) {
        final List<List<String>> tried = trying;
        trying = Collections.emptyList();
        if (status / 100 == 2) {
            left.removeAll(tried);
            narrowed(tried.size());
        } else if (status == BAD_REQUEST) {
            rejectedIn(tried, faulted);
        }
    }

    List<List<String>> getRejected() {
        return Collections.unmodifiableList(rejected);
    }

    private void rejectedIn(final List<List<String>> tried, final Predicate<String> faulted) {
        final List<List<String>> named = tried.stream().filter(item -> item.stream().anyMatch(faulted))
                .collect(Collectors.toList());
        if (named.isEmpty() && tried.size() > 1) {
            failing = tried.size();
            size = (failing + 1) / 2;
            return;
        }
        final List<List<String>> dropped = named.isEmpty() ? tried : named;
        left.removeAll(dropped);
        rejected.addAll(dropped);
        narrowed(named.isEmpty() ? 1 : failing);
    }

    // The items of the failing group no longer left: the rest of it is halved, or, with none, every item left is sent
    private void narrowed(final int gone) {
        failing = Math.max(0, failing - gone);
        size = failing > 0 ? (failing + 1) / 2 : left.size();
    }
}
