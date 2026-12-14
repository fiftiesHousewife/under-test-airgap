package io.github.fiftieshousewife.airgap.localstart.explore.declared.fixture;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.fixture.search.AdHocSearch;

// A service beside the search's body's package that reads its channel, through its getter, and not its entities
public final class SearchChannels {

    private SearchChannels() {
    }

    public static String channelOf(final AdHocSearch search) {
        return search.getChannel();
    }
}
