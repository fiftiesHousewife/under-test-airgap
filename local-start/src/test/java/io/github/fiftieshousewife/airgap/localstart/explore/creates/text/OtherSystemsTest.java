package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

class OtherSystemsTest {

    @Test
    void findsAConnectionThatFailedAmongTheExceptionsARequestMet() {
        assertAll(
                () -> assertThat(OtherSystems.reached("MailSendException: failed\njava.net.ConnectException: refused"))
                        .isTrue(),
                () -> assertThat(OtherSystems.reached("java.net.UnknownHostException: mail.example.invalid")).isTrue(),
                () -> assertThat(OtherSystems.reached("java.lang.NullPointerException: locale")).isFalse(),
                () -> assertThat(OtherSystems.reached(null)).isFalse());
    }
}
