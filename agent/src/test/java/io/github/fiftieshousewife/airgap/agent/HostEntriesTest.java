package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import org.junit.jupiter.api.Test;

// A host entry names a host exactly, or, begun *., every name below the domain after it, never the domain itself;
// with a port, only that port. A * anywhere else, or before fewer than two names, is refused, since it would match
// nearly any host.
class HostEntriesTest {

    @Test
    void matchesHostsBelowAWildcardsDomain() {
        assertAll(
                () -> assertThat(HostEntries.matches("*.prod.example.invalid", "db.prod.example.invalid", 5432))
                        .isTrue(),
                () -> assertThat(HostEntries.matches("*.prod.example.invalid", "a.b.prod.example.invalid", -1))
                        .isTrue(),
                () -> assertThat(HostEntries.matches("*.prod.example.invalid", "prod.example.invalid", 443)).isFalse(),
                () -> assertThat(HostEntries.matches("*.prod.example.invalid", "dbprod.example.invalid", 1)).isFalse(),
                () -> assertThat(HostEntries.matches("*.prod.example.invalid:443", "db.prod.example.invalid", 443))
                        .isTrue(),
                () -> assertThat(HostEntries.matches("*.prod.example.invalid:443", "db.prod.example.invalid", 80))
                        .isFalse(),
                () -> assertThat(HostEntries.matches("2001:db8::1", "2001:db8::1", 443)).isTrue(),
                () -> assertThat(new Allowlist(List.of("*.Stand-ins.Example.invalid"))
                        .allows(Kind.HOST_LOOKUP, Target.ofLookup("rates.stand-ins.example.invalid"))).isTrue());
    }

    @Test
    void refusesWildcardsThatWouldMatchNearlyAnything() {
        assertAll(
                () -> assertThatThrownBy(() -> new Allowlist(List.of("*"))).hasMessageContaining("nearly any host"),
                () -> assertThatThrownBy(() -> new Allowlist(List.of("*.invalid"))).hasMessageContaining("*.prod"),
                () -> assertThatThrownBy(() -> new Allowlist(List.of("db.*.example.invalid")))
                        .isInstanceOf(IllegalArgumentException.class),
                () -> assertThatThrownBy(() -> new Allowlist(List.of("*:443")))
                        .isInstanceOf(IllegalArgumentException.class),
                () -> assertThat(new Allowlist(List.of("process:*git*", "native:*sqlitejdbc")).getEntries())
                        .hasSize(2));
    }
}
