package io.github.fiftieshousewife.airgap.agent.comparisons;

import io.github.fiftieshousewife.airgap.agent.Json;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

// The table of every comparison and method the rewritten classes hold, by the number each probe passes, written once
// a run as each class is rewritten, so an outcome carries numbers rather than its place's texts: a comparison's line
// holds where it is, which comparison of its method it is, its kind, the name its value was read by and the relation
// a jump tests; a method's, its name, descriptor and the line of each call it makes, in order. The lines are held
// until a request ends, or until many are, and written before the request's own file appears, so every number a
// request's file holds is in the table by then
final class PlaceTable {

    private static final int WRITTEN_AT = 5_000;
    private static final AtomicInteger METHODS = new AtomicInteger();
    private static final List<String> HELD = new ArrayList<>();
    private static volatile File file;

    private PlaceTable() {
    }

    static void open(final File into) {
        file = into;
    }

    static String place(final int number, final Place place) {
        return new Json().number("place", number)
                .field("at", place.getAt())
                .number("comparison", place.getComparison())
                .field("kind", place.getKind())
                .field("read", place.getRead())
                .field("relation", place.getRelation())
                .toString();
    }

    // A new method's number
    static int method() {
        return METHODS.getAndIncrement();
    }

    static String method(final int number, final MethodCalls calls) {
        return new Json().number("method", number)
                .field("name", calls.getName())
                .field("descriptor", calls.getDescriptor())
                .numbers("lines", calls.getLines())
                .toString();
    }

    static void written(final List<String> lines) {
        if (file == null || lines.isEmpty()) {
            return;
        }
        synchronized (HELD) {
            HELD.addAll(lines);
            if (HELD.size() >= WRITTEN_AT) {
                flushed();
            }
        }
    }

    static void flushed() {
        final File into = file;
        synchronized (HELD) {
            if (into != null && !HELD.isEmpty()) {
                Lines.append(into, HELD);
            }
            HELD.clear();
        }
    }
}
