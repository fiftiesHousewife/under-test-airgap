package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import lombok.Getter;

@Getter
public final class Unknown extends Term {

    public static final Unknown LOOP = new Unknown("loop");
    private static final long serialVersionUID = 1L;
    private final String why;

    public Unknown(final String why) {
        this.why = why;
    }

    /** @return whether the term holds, at any depth, the value a loop carries round */
    public static boolean holdsALoop(final Term e) {
        return Terms.within(e).anyMatch(LOOP::equals);
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof Unknown && ((Unknown) o).why.equals(why);
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(why);
    }

    @Override
    public String toString() {
        return "?" + why;
    }
}
