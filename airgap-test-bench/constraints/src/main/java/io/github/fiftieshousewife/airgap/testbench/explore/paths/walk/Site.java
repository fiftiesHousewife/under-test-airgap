package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.io.Serializable;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Builder(toBuilder = true)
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
    private final String rethrownAs;

    /**
     * @param thrown the exception path reading read the site throws, if it read one
     * @return the exception the site ends the request with: a null use's; a saved row's, which is what a catch block
     *     around it throws in place of the database's refusal, else the repository's; else the one thrown
     */
    public String exceptionWith(final String thrown) {
        if (NULL_USE.equals(kind)) {
            return NULL_POINTER;
        }
        if (ROW_SAVED.equals(kind)) {
            return rethrownAs == null ? DATA_INTEGRITY : rethrownAs;
        }
        return thrown;
    }

    @Override
    public String toString() {
        return kind + " at " + where + " code=" + Codes.render(code) + " " + arguments
                + (rethrownAs == null ? "" : " rethrown as " + rethrownAs);
    }
}
