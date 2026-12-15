package io.github.fiftieshousewife.airgap.localstart.explore.login;

import java.util.Collection;
import java.util.List;

// The messages the application sent out, as the mail and SMS stand-ins logged them: whether a request sent back a code
// one of them holds, how many there are, and the codes the newest holds
interface Mailbox {

    boolean holdsCode(Collection<String> values);

    int count();

    List<String> newestCodes();
}
