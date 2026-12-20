package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

/** A value the walk reads, as an expression over the handler's parameters, constants, fields and calls. */
@SuppressFBWarnings(value = "EI_EXPOSE_REP",
        justification = "A term is never changed once built, and the walk shares its parts rather than copy them")
public abstract class Term implements Serializable {

    private static final long serialVersionUID = 1L;
    private transient String madeText;
    private transient Set<String> fieldsRead;

    /** @return its text, made once */
    public final String text() {
        if (madeText == null) {
            madeText = String.valueOf(this);
        }
        return madeText;
    }

    /** @return the body's fields it reads, found once */
    public final Set<String> fields() {
        if (fieldsRead == null) {
            final Set<String> out = new HashSet<>();
            BodyPaths.collect(this, out, 0);
            fieldsRead = out;
        }
        return fieldsRead;
    }
}
