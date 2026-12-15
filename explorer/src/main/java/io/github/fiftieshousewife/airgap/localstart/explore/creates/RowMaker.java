package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;

/** Gives a row for a lookup no row met: one a create makes, or one made with SQL (see the explorer's sqlrows). */
public interface RowMaker {

    /**
     * @param lookup the lookup that found no row
     * @return the row made for it, a look again for the rows a create made, or the asking create's end
     */
    GivenRow make(Lookup lookup);
}
