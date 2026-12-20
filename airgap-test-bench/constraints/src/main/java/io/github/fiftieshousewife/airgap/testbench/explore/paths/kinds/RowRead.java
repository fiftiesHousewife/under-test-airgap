package io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Names;
import java.beans.Introspector;
import java.util.Optional;

/**
 * A read of one row by id: a find or get call, with arguments, on a class whose simple name holds Repository after
 * the kind of row, as Spring Data's repositories are named.
 */
public final class RowRead {

    private static final String REPOSITORY = "Repository";

    private RowRead() {
    }

    /**
     * @param call a call in a path's conditions
     * @return the kind of row it reads, such as {@code client}, if it reads one by id
     */
    public static Optional<String> kindOf(final CallOf call) {
        final String named = Names.simple(call.getOwner());
        final String owner = named.substring(named.lastIndexOf('$') + 1);
        final int at = owner.indexOf(REPOSITORY);
        if (at <= 0 || call.getArguments().isEmpty() || !isRead(call.getName())) {
            return Optional.empty();
        }
        return Optional.of(Introspector.decapitalize(owner.substring(0, at)));
    }

    private static boolean isRead(final String name) {
        return name.startsWith("find") || name.startsWith("get");
    }
}
