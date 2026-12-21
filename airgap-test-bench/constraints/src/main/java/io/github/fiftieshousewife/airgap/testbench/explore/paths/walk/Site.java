package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.io.Serializable;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Builder
@Getter
@SuppressWarnings("serial")
public final class Site implements Serializable {

    public static final String NULL_USE = "null use";
    public static final String NULL_POINTER = "java/lang/NullPointerException";
    public static final String ROW_SAVED = "row saved";
    public static final String DATA_INTEGRITY = "org/springframework/dao/DataIntegrityViolationException";
    private static final long serialVersionUID = 1L;
    private final String where;
    private final String kind;
    private final Term code;
    private final List<Term> arguments;

    /**
     * @param thrown the exception the site throws, where path reading read one
     * @return the exception a site of the kind ends the request with: a null use's, a saved row's the database
     *     refuses, else the one thrown
     */
    public static String exceptionOf(final String kind, final String thrown) {
        if (NULL_USE.equals(kind)) {
            return NULL_POINTER;
        }
        return ROW_SAVED.equals(kind) ? DATA_INTEGRITY : thrown;
    }

    @Override
    public String toString() {
        return kind + " at " + where + " code=" + Codes.render(code) + " " + arguments;
    }
}
