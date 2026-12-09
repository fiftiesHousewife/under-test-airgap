package io.github.fiftieshousewife.airgap.agent.addresses;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class JndiUrlsTest {

    @Test
    void readsAnAuthorityThatBeginsWithItsPort() {
        assertAll(
                () -> assertEquals("", JndiUrls.hostOf(":389")),
                () -> assertEquals(389, JndiUrls.portOf(":389")));
    }

    @Test
    void leavesOutTheUserOnlyFromTheAuthority() {
        assertAll(
                () -> assertEquals("//host/x", JndiUrls.withoutUserInfo("//user:secret@host/x")),
                () -> assertEquals("ldap://h/@x", JndiUrls.withoutUserInfo("ldap://h/@x")),
                () -> assertEquals("ldap://h:389", JndiUrls.withoutUserInfo("ldap://u@h:389")));
    }
}
