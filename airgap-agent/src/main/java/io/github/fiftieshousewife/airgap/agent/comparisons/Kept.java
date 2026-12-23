package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// One thread's comparisons in the request it serves, written to the request's file a thousand at a time and as the
// request ends, when the file is completed, even one with none, at most 200,000 a request; and the places whose values
// the explorer wants kept, read once a request, every place's where it listed none
final class Kept {

    private static final int MOST = 200_000;
    private static final int WRITTEN_AT = 1_000;
    private final List<String> lines = new ArrayList<>();
    private String request;
    private int total;
    private Set<String> wanted;
    private boolean wantedRead;

    boolean takes(final String id) {
        if (!id.equals(request)) {
            write();
            request = id;
            total = 0;
            wantedRead = false;
        }
        return total < MOST;
    }

    boolean keepsValuesAt(final int place) {
        if (!wantedRead) {
            wanted = RequestFiles.wanted(request);
            wantedRead = true;
        }
        final Place p = Places.get(place);
        return wanted == null || wanted.contains(p.getAt() + "#" + p.getComparison());
    }

    void add(final List<String> more) {
        if (request == null || more.isEmpty()) {
            return;
        }
        lines.addAll(more);
        total += more.size();
        if (lines.size() >= WRITTEN_AT) {
            write();
        }
    }

    void ended(final String id, final List<String> last) {
        if (id.equals(request)) {
            add(last);
            write();
            request = null;
        }
        PlaceTable.flushed();
        RequestFiles.ended(id);
    }

    private void write() {
        if (request != null && !lines.isEmpty()) {
            RequestFiles.append(request, lines);
        }
        lines.clear();
    }
}
