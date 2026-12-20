package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Objects;
import lombok.Getter;

@Getter
public final class BodyRead extends Term {

    private static final long serialVersionUID = 1L;
    private final Term name;
    private final Term parent;
    private final String how;

    public BodyRead(final Term name, final Term parent, final String how) {
        this.name = name;
        this.parent = parent;
        this.how = how;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof BodyRead && Objects.equals(((BodyRead) o).name, name)
                && Objects.equals(((BodyRead) o).parent, parent) && ((BodyRead) o).how.equals(how);
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(name, parent, how);
    }

    @Override
    public String toString() {
        return "body[" + BodyPaths.path(this) + "]" + ("has".equals(how) ? ".present" : "");
    }
}
