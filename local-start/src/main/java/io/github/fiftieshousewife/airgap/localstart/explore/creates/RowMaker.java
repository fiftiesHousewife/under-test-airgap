package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.Optional;

/** Gives a row for a lookup no row met: one a create makes, or one made with SQL (see the explorer's sqlrows). */
public interface RowMaker {

    /**
     * @param lookup the lookup that found no row
     * @return why the row couldn't be had, if it couldn't
     */
    Optional<String> make(Lookup lookup);
}
