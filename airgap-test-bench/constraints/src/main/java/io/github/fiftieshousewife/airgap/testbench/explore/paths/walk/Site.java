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
    private static final long serialVersionUID = 1L;
    private final String where;
    private final String kind;
    private final Term code;
    private final List<Term> arguments;

    @Override
    public String toString() {
        return kind + " at " + where + " code=" + Codes.render(code) + " " + arguments;
    }
}
