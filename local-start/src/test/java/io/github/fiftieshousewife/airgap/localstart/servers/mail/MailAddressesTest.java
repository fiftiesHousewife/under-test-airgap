package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A mail system no setting points at, its address on this machine, is listened for at that port; and STARTTLS is
// offered only where a setting trusting the stand-in's certificate is written
class MailAddressesTest {

    private static ExternalSystem system(final String address, final List<String> settings) {
        return ExternalSystem.builder().id("mail").addresses(List.of(address)).approach(MailServers.APPROACH)
                .settings(settings).build();
    }

    @Test
    void listensOnTheSystemsOwnAddressOnThisMachineWhereNoSettingPointsAtIt() {
        assertAll(
                () -> assertThat(MailAddresses.ownPort(system("localhost:3025", List.of()))).isEqualTo(3025),
                () -> assertThat(MailAddresses.ownPort(system("smtp://127.0.0.1:2525", List.of()))).isEqualTo(2525),
                () -> assertThat(MailAddresses.ownPort(system("localhost:3025", List.of("spring.mail.host"))))
                        .isZero(),
                () -> assertThat(MailAddresses.ownPort(system("smtp.example.invalid:25", List.of()))).isZero());
    }

    @Test
    void offersStartTlsOnlyWhereTheApplicationTrustsTheCertificate() {
        assertAll(
                () -> assertThat(MailAddresses.trusted(system("localhost:3025", List.of()))).isFalse(),
                () -> assertThat(MailAddresses.trusted(system("smtp.example.invalid:25", List.of("spring.mail.host"))))
                        .isTrue(),
                () -> assertThat(MailAddresses.trusted(system("smtp.example.invalid:25", List.of()).toBuilder()
                        .also(Map.of("mail.smtp.ssl.trust", "127.0.0.1")).build())).isTrue());
    }
}
