package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.Optional;

/** Gives a row for a lookup no row met: one a create makes, or one made with SQL (see the explorer's sqlrows). */
public interface RowMaker {

    /**
     * @param lookup the lookup that found no row
     * @return the asking create's end, if the row can't be had: it still needs the row, it is blocked, or it stopped
     *     with why the row couldn't be made
     */
    Optional<Next> make(Lookup lookup);
}
