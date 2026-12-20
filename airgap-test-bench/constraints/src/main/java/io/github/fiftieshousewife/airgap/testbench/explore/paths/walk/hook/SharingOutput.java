package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Writes objects with each term equal to one written already written as a reference to it, so a large term repeated in
 * many paths is written once.
 */
public final class SharingOutput extends ObjectOutputStream {

    private final Map<Term, Term> written = new HashMap<>();

    /**
     * @param out where the objects are written
     * @throws IOException if the stream's header can't be written
     */
    public SharingOutput(final OutputStream out) throws IOException {
        super(out);
        enableReplaceObject(true);
    }

    @Override
    protected Object replaceObject(final Object o) {
        return o instanceof Term ? written.computeIfAbsent((Term) o, t -> t) : o;
    }
}
