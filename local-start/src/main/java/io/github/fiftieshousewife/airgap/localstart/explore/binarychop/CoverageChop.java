package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import java.util.AbstractMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// One route's coverage chop, from its first 2xx: the optional items that try didn't send, each sent in a group with the
// fields of a 2xx, so each field's column is found. The first try sends every item. A 400 naming a field takes the
// items holding one out, each a Suspect checked before the next group, and the next try sends every item left. A 400
// naming none marks its group failing and sends its first half; a 2xx to that half leaves the rest failing, which is
// halved in turn without being sent whole, as delta debugging does; an item sent alone and rejected is dropped. Any
// other response sends the group again, as a row it needed may since have been made, once for each status: that
// status again is the group's fault, as the fields of a 2xx got one without it, so it halves as a 400 naming none does
final class CoverageChop {

    private static final int BAD_REQUEST = 400;
    private final List<List<String>> left;
    private final List<Map.Entry<List<String>, List<String>>> settled = new ArrayList<>();
    private final Deque<Suspect> suspects = new ArrayDeque<>();
    private List<List<String>> trying = Collections.emptyList();
    private int size;
    private int failing;
    private final Set<Integer> sentAgainAfter = new HashSet<>();
    private int taken;

    CoverageChop(final List<List<String>> items) {
        this.left = new ArrayList<>(items);
        this.size = left.size();
    }

    boolean isOn() {
        return !left.isEmpty() || !suspects.isEmpty();
    }

    List<String> adding() {
        if (!suspects.isEmpty()) {
            return suspects.peek().adding();
        }
        if (trying.isEmpty() && isOn()) {
            trying = new ArrayList<>(left.subList(0, Math.min(size, left.size())));
        }
        return trying.stream().flatMap(List::stream).collect(Collectors.toList());
    }

    void after(final int status, final Predicate<String> faulted) {
        if (!suspects.isEmpty()) {
            checked(suspects.peek(), status);
            return;
        }
        final List<List<String>> tried = trying;
        trying = Collections.emptyList();
        if (status / 100 == 2) {
            left.removeAll(tried);
            narrowed(tried.size());
        } else if (status == BAD_REQUEST || !sentAgainAfter.add(status)) {
            rejectedIn(tried, faulted);
        }
    }

    // Each item found rejected, with none beside it, or rejected only beside the other item it is paired with
    List<Map.Entry<List<String>, List<String>>> getSettled() {
        return Collections.unmodifiableList(settled);
    }

    // Those settled since the last call
    List<Map.Entry<List<String>, List<String>>> takeSettled() {
        final List<Map.Entry<List<String>, List<String>>> since = new ArrayList<>(settled.subList(taken,
                settled.size()));
        taken = settled.size();
        return since;
    }

    private void rejected(final List<String> item, final List<String> beside) {
        settled.add(new AbstractMap.SimpleImmutableEntry<>(item, beside));
    }

    private void checked(final Suspect suspect, final int status) {
        suspect.after(status);
        if (suspect.isSettled()) {
            suspects.pop();
            if (suspect.isRejected()) {
                rejected(suspect.getItem(), Collections.emptyList());
            }
            suspect.apartFrom().ifPresent(other -> rejected(suspect.getItem(), other));
        }
    }

    private void rejectedIn(final List<List<String>> tried, final Predicate<String> faulted) {
        final List<List<String>> named = tried.stream().filter(item -> item.stream().anyMatch(faulted))
                .collect(Collectors.toList());
        if (named.isEmpty() && tried.size() > 1) {
            failing = tried.size();
            size = (failing + 1) / 2;
            return;
        }
        left.removeAll(named.isEmpty() ? tried : named);
        suspected(tried, named);
        narrowed(named.isEmpty() ? 1 : failing);
    }

    // An item rejected alone is settled; each named beside others is checked as a Suspect
    private void suspected(final List<List<String>> tried, final List<List<String>> named) {
        if (tried.size() == 1) {
            rejected(tried.get(0), Collections.emptyList());
            return;
        }
        final List<List<String>> others = new ArrayList<>(tried);
        others.removeAll(named);
        named.forEach(item -> suspects.add(new Suspect(item, others)));
    }

    // The items of the failing group no longer left: the rest of it is halved, or, with none, every item left is sent
    private void narrowed(final int gone) {
        failing = Math.max(0, failing - gone);
        size = failing > 0 ? (failing + 1) / 2 : left.size();
    }
}
