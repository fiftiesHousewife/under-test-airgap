package io.github.fiftieshousewife.airgap.localstart.explore.login;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.faults.SentMessages;
import java.io.File;
import java.util.Collection;
import java.util.List;

// The messages the mail and SMS stand-ins logged in the loop's folder (see SentMessages)
final class StandInMailbox implements Mailbox {

    private final File folder;

    StandInMailbox(final File folder) {
        this.folder = folder;
    }

    @Override
    public boolean holdsCode(final Collection<String> values) {
        return SentMessages.holdsCode(folder, values);
    }

    @Override
    public int count() {
        return SentMessages.count(folder);
    }

    @Override
    public List<String> newestCodes() {
        return SentMessages.newestCodes(folder);
    }
}
