package io.github.fiftieshousewife.airgap.agent.requests;

import java.util.HashSet;
import java.util.Set;

// One thread's request: how deep inside filter chains and servlets it is, counted, so a request forwarded inside
// another keeps its id until the outermost ends; its id; and the exceptions kept for it, at most 20, each class and
// message once, as frameworks make many for control flow and wrap one in several layers
final class Served {

    private static final int MOST = 20;
    private final Set<String> kept = new HashSet<>();
    private int depth;
    private String id;

    // Whether the request has just entered its outermost filter chain or servlet
    boolean entered() {
        return depth++ == 0;
    }

    void identify(final String sent) {
        id = sent;
        kept.clear();
    }

    // Whether the request has just left its outermost filter chain or servlet
    boolean left() {
        depth = Math.max(0, depth - 1);
        if (depth == 0) {
            id = null;
            kept.clear();
        }
        return depth == 0;
    }

    boolean keeps(final Throwable thrown) {
        return id != null && kept.size() < MOST && kept.add(thrown.getClass().getName() + ": " + thrown.getMessage());
    }

    String getId() {
        return id;
    }
}
