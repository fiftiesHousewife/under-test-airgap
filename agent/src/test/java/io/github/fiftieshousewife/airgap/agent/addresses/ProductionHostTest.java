package io.github.fiftieshousewife.airgap.agent.addresses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.settings.SettingsFile;
import org.junit.jupiter.api.Test;

// A production machine is one whose short host name matches production_hosts in full, ignoring case: by default a
// name ending in p. The name is HOSTNAME's, else COMPUTERNAME's, an empty one counting as none, else the system's.
class ProductionHostTest {

    @Test
    void knowsAProductionHostByItsShortName() {
        final String byDefault = SettingsFile.DEFAULT_PRODUCTION_HOSTS;
        assertAll(
                () -> assertThat(ProductionHost.isOne("ledger01p", byDefault)).isTrue(),
                () -> assertThat(ProductionHost.isOne("LEDGER01P.corp.example", byDefault)).isTrue(),
                () -> assertThat(ProductionHost.isOne("ledger01d.corp.example", byDefault)).isFalse(),
                () -> assertThat(ProductionHost.isOne("MacBook-Air-6.local", byDefault)).isFalse(),
                () -> assertThat(ProductionHost.isOne("build.example", "build")).isTrue(),
                () -> assertThat(ProductionHost.isOne("laptop", "(?!laptop|desktop).*p")).isFalse(),
                () -> assertThat(ProductionHost.isOne(null, byDefault)).isFalse());
    }

    @Test
    void takesTheHostNameFromTheFirstVariableThatHoldsOneAndAsksTheSystemWhenNeitherDoes() {
        assertAll(
                () -> assertThat(ProductionHost.firstOf("ledger01p", "LEDGER")).isEqualTo("ledger01p"),
                () -> assertThat(ProductionHost.firstOf("", "LEDGER01P")).isEqualTo("LEDGER01P"),
                () -> assertThat(ProductionHost.firstOf(null, "LEDGER01P")).isEqualTo("LEDGER01P"),
                () -> assertThat(ProductionHost.firstOf("", "")).isNull(),
                () -> assertThat(ProductionHost.firstOf(null, null)).isNull());
    }

    @Test
    void readsThePatternFromTheSettingsFile() {
        assertAll(
                () -> assertThat(SettingsFile.read("").getProductionHosts()).isEqualTo(".*p"),
                () -> assertThat(SettingsFile.read("production_hosts: \"prd-.*\"\n").getProductionHosts())
                        .isEqualTo("prd-.*"),
                () -> assertThatIllegalArgumentException()
                        .isThrownBy(() -> SettingsFile.read("production_hosts: \"(\"\n"))
                        .withMessageContaining("isn't a regular expression"));
    }
}
