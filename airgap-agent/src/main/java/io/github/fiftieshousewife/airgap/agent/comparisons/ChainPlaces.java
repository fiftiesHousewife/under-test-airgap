package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.util.Arrays;

// One thread's chain of the rewritten methods it is in: each place's method, and the call its method is making,
// NO_CALL before the first
final class ChainPlaces {

    private static final String NONE = CallChain.NO_CALL + "," + CallChain.NO_CALL;
    private int[] methods = new int[64];
    private int[] calls = new int[64];
    private int depth;

    void entered(final int method) {
        if (depth == calls.length) {
            methods = Arrays.copyOf(methods, depth * 2);
            calls = Arrays.copyOf(calls, depth * 2);
        }
        methods[depth] = method;
        calls[depth++] = CallChain.NO_CALL;
    }

    void calling(final int call) {
        if (depth > 0) {
            calls[depth - 1] = call;
        }
    }

    void left() {
        if (depth > 0) {
            depth--;
        }
    }

    void emptied() {
        depth = 0;
    }

    String leadingCall() {
        return depth > 1 ? methods[depth - 2] + "," + calls[depth - 2] : NONE;
    }
}
