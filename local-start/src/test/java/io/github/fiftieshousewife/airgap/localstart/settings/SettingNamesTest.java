package io.github.fiftieshousewife.airgap.localstart.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// A setting holds a host or a port when its last word says so, whole: ghost and passport hold neither.
class SettingNamesTest {

    @Test
    void judgesByTheLastWholeWord() {
        assertAll(
                () -> assertThat(SettingNames.isHost("billing.tenant.host")).isTrue(),
                () -> assertThat(SettingNames.isHost("DB_HOSTNAME")).isTrue(),
                () -> assertThat(SettingNames.isHost("tenantHost")).isTrue(),
                () -> assertThat(SettingNames.isHost("db-host")).isTrue(),
                () -> assertThat(SettingNames.isHost("host")).isTrue(),
                () -> assertThat(SettingNames.isHost("ghost")).isFalse(),
                () -> assertThat(SettingNames.isHost("app.ghost")).isFalse(),
                () -> assertThat(SettingNames.isHost("db.host.timeout")).isFalse(),
                () -> assertThat(SettingNames.isPort("billing.tenant.port")).isTrue(),
                () -> assertThat(SettingNames.isPort("DB_PORT")).isTrue(),
                () -> assertThat(SettingNames.isPort("dbPort")).isTrue(),
                () -> assertThat(SettingNames.isPort("passport")).isFalse(),
                () -> assertThat(SettingNames.isPort("support")).isFalse());
    }

    @Test
    void namesThePortSettingBesideAHostSettingInItsOwnCase() {
        assertAll(
                () -> assertThat(SettingNames.portBeside("spring.mail.host")).isEqualTo("spring.mail.port"),
                () -> assertThat(SettingNames.portBeside("MAIL_HOSTNAME")).isEqualTo("MAIL_PORT"),
                () -> assertThat(SettingNames.portBeside("smtpHost")).isEqualTo("smtpPort"),
                () -> assertThat(SettingNames.portBeside("mail.url")).isEqualTo("mail.url"));
    }

    @Test
    void namesTheSettingThatTrustsTheMailServersCertificateBesideItsHost() {
        assertAll(
                () -> assertThat(SettingNames.trustBeside("spring.mail.host"))
                        .isEqualTo("spring.mail.properties.mail.smtp.ssl.trust"),
                () -> assertThat(SettingNames.trustBeside("mail.smtp.host")).isEqualTo("mail.smtp.ssl.trust"),
                () -> assertThat(SettingNames.trustBeside("app.mail.smtps.host")).isEqualTo("app.mail.smtps.ssl.trust"),
                () -> assertThat(SettingNames.trustBeside("MAIL_HOSTNAME")).isNull());
    }
}
