package io.github.fiftieshousewife.airgap.dialects.recorded;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

// The values bound to one prepared statement's placeholders by position, as each is set, and each set added to a
// batch; a placeholder set by name, a call's, isn't kept
final class Bindings {

    private final Map<Integer, BoundValue> current = new TreeMap<>();
    private final List<List<BoundValue>> batched = new ArrayList<>();

    void noted(final String method, final Object[] arguments) {
        if (method.startsWith("clear")) {
            cleared(method);
        } else if ("addBatch".equals(method)) {
            added(arguments);
        } else if (isSetByPosition(method, arguments)) {
            set((Integer) arguments[0], "setNull".equals(method) ? null : arguments[1]);
        }
    }

    // clearParameters forgets the values set; clearBatch, the sets added to the batch
    private void cleared(final String method) {
        if ("clearParameters".equals(method)) {
            current.clear();
        } else if ("clearBatch".equals(method)) {
            batched.clear();
        }
    }

    // A set of values added to the batch: addBatch with no SQL of its own
    private void added(final Object[] arguments) {
        if (isEmpty(arguments)) {
            batched.add(new ArrayList<>(current.values()));
        }
    }

    private void set(final int position, final Object value) {
        current.put(position, new BoundValue(position, Texts.typeOf(value), Texts.of(value)));
    }

    private static boolean isEmpty(final Object[] arguments) {
        return arguments == null || arguments.length == 0;
    }

    private static boolean isSetByPosition(final String method, final Object[] arguments) {
        return method.startsWith("set") && arguments != null && arguments.length >= 2
                && arguments[0] instanceof Integer;
    }

    // The values of each run an execute makes: the set bound now, or, for a batch, each set added since the last,
    // which the batch then holds no more, whether it runs or fails
    List<List<BoundValue>> ran(final String method) {
        if (!method.startsWith("executeBatch") && !method.startsWith("executeLargeBatch")) {
            return Collections.singletonList(new ArrayList<>(current.values()));
        }
        final List<List<BoundValue>> each = new ArrayList<>(batched);
        batched.clear();
        return each;
    }
}
