package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// One route's binary chop: the items it was stuck without, each the fields of one item of an array or object or a field
// of its own, and the response it was stuck on. Each try adds the first half of the items left. A response unlike the
// one stuck on, by status or by body with its numbers left out, keeps that half; one alike drops it. An item that
// changes the response alone, without the response faulting it, is the one found.
final class BinaryChop {

    private static final Pattern NUMBERS = Pattern.compile("\\d+");
    private final String stuckOn;
    private List<List<String>> left;
    private List<List<String>> trying = Collections.emptyList();

    BinaryChop(final List<List<String>> items, final int status, final String body) {
        this.left = new ArrayList<>(items);
        this.stuckOn = shapeOf(status, body);
    }

    boolean isOn() {
        return !left.isEmpty();
    }

    // The fields the try adds, chosen at the try's first question and kept until its response
    List<String> adding() {
        if (trying.isEmpty() && isOn()) {
            trying = new ArrayList<>(left.subList(0, (left.size() + 1) / 2));
        }
        return trying.stream().flatMap(List::stream).collect(Collectors.toList());
    }

    // The item found by the try's response, or none yet. A response faulting a field the try sent, such as for a value
    // it can't read, gives no verdict: each item holding such a field leaves the chop, and the next try halves the rest
    List<String> after(final int status, final String body, final Predicate<String> faulted) {
        final List<List<String>> tried = trying;
        trying = Collections.emptyList();
        if (tried.isEmpty() || left.removeIf(item -> item.stream().anyMatch(faulted))) {
            return Collections.emptyList();
        }
        if (shapeOf(status, body).equals(stuckOn)) {
            left = new ArrayList<>(left.subList(tried.size(), left.size()));
            return Collections.emptyList();
        }
        if (tried.size() == 1) {
            left = Collections.emptyList();
            return tried.get(0);
        }
        left = tried;
        return Collections.emptyList();
    }

    private static String shapeOf(final int status, final String body) {
        return status + " " + NUMBERS.matcher(body).replaceAll("");
    }
}
