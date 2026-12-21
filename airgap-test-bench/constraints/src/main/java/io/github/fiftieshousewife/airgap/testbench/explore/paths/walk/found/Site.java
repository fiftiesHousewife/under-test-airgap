package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
    private final String place;
    private final String kind;
    private final Term code;
    private final List<Term> arguments;
    private final String rethrownAs;
    private final String thrown;
    private final List<String> via;

    /**
     * @return what tells how the site ends a request from how another does, whatever calls reached it: its
     *     instruction, kind, code and arguments, and the exceptions it throws
     */
    public List<Object> ending() {
        return Arrays.asList(place, kind, code, arguments, rethrownAs, thrown);
    }

    /** @return the site as a caller sees it, reached through the caller's call at the place given */
    public Site through(final String call) {
        final List<String> calls = new ArrayList<>();
        calls.add(call);
        calls.addAll(calls());
        return toBuilder().via(calls).build();
    }

    private List<String> calls() {
        return via == null ? Collections.emptyList() : via;
    }

    /**
     * @return the exception the site ends the request with: a null use's; a saved row's, which is what a catch block
     *     around it throws in place of the database's refusal, else the repository's; else the one it throws, or none
     *     for a site that adds to a list of errors
     */
    public String exception() {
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
