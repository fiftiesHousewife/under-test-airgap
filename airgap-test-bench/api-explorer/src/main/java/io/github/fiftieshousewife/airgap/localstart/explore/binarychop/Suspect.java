package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// An item a 400 named while it was sent with others. Sent alone, a 400 confirms the application rejects it. A 2xx
// shows it was rejected only beside another: the items it was sent with are halved, each half sent with it, and the
// half that gets a 400 halved again, until one item is left that gets a 400 with it alone. A 2xx to every half settles
// it with no other item found. Any other failing status counts as a 400 once it comes again (FailingStatuses)
final class Suspect {

    private final List<String> item;
    private final FailingStatuses failing = new FailingStatuses();
    private List<List<String>> others;
    private List<List<String>> trying = Collections.emptyList();
    private boolean alone = true;
    private boolean settled;
    private boolean rejected;
    private List<String> other = Collections.emptyList();

    Suspect(final List<String> item, final List<List<String>> others) {
        this.item = item;
        this.others = new ArrayList<>(others);
    }

    List<String> adding() {
        trying = alone ? Collections.emptyList() : new ArrayList<>(others.subList(0, (others.size() + 1) / 2));
        return Stream.concat(item.stream(), trying.stream().flatMap(List::stream)).collect(Collectors.toList());
    }

    void after(final int status) {
        final boolean rejectedNow = failing.rejects(status);
        if (status / 100 != 2 && !rejectedNow) {
            return;
        }
        if (alone) {
            sentAlone(rejectedNow);
        } else {
            sentBeside(rejectedNow);
        }
    }

    private void sentAlone(final boolean rejectedAlone) {
        rejected = rejectedAlone;
        alone = false;
        settled = rejected || others.isEmpty();
    }

    private void sentBeside(final boolean rejectedBeside) {
        if (rejectedBeside) {
            others = trying;
            settled = trying.size() == 1;
            other = settled ? trying.get(0) : other;
        } else {
            others.removeAll(trying);
            settled = others.isEmpty();
        }
    }

    boolean isSettled() {
        return settled;
    }

    boolean isRejected() {
        return rejected;
    }

    List<String> getItem() {
        return item;
    }

    // The item it is rejected beside, once settled with one found
    Optional<List<String>> apartFrom() {
        return other.isEmpty() ? Optional.empty() : Optional.of(other);
    }
}
