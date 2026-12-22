package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.TypeHierarchy;

/** What an exception thrown does: the catch blocks that catch it, and the status it ends a request with. */
public final class Outcomes {

    private final ErrorMappers mappers;
    private final CatchBlocks blocks;

    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The walk's own mappers and types, shared")
    public Outcomes(final ErrorMappers mappers, final TypeHierarchy types) {
        this.mappers = mappers;
        this.blocks = new CatchBlocks(types);
    }

    /** @return the status an exception thrown out of the handler ends a request with; 400 for none, an error list's */
    public int statusOf(final String exception) {
        return exception == null ? StatusNumbers.BAD_REQUEST : mappers.statusOf(exception);
    }

    /**
     * @param caught the type a catch block catches, null for one that catches all
     * @return whether the block catches the type thrown
     */
    public boolean catches(final String caught, final String thrown) {
        return blocks.catches(caught, thrown);
    }
}
