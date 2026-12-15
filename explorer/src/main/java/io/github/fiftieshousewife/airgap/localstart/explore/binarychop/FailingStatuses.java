package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import java.util.HashSet;
import java.util.Set;

// Whether a chop's try was rejected: at once for a 400; for any other failing status the second time it comes, as the
// first may be for a row the request needed that is made later, so the same fields are sent again once
final class FailingStatuses {

    private static final int BAD_REQUEST = 400;
    private final Set<Integer> sentAgainAfter = new HashSet<>();

    boolean rejects(final int status) {
        return status == BAD_REQUEST || status / 100 != 2 && !sentAgainAfter.add(status);
    }
}
