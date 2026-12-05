package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class AllowlistRendezvousTest {

    private static Target service(final String service) {
        return Target.ofRendezvous(service, "tibrv:" + service, null);
    }

    @Test
    void allowsRendezvousServicesOnlyByTibrvEntriesExactlyOrByWildcards() {
        final Allowlist exact = new Allowlist(Arrays.asList("tibrv:7500", "7600", "native:7700"));
        final Allowlist wildcard = new Allowlist(Arrays.asList("tibrv:75*"));

        assertAll(
                () -> assertThat(exact.allows(Kind.TIBCO_RV, service("7500"))).isTrue(),
                () -> assertThat(exact.allows(Kind.TIBCO_RV, service("7600"))).as("a host entry").isFalse(),
                () -> assertThat(exact.allows(Kind.TIBCO_RV, service("7700"))).as("a native entry").isFalse(),
                () -> assertThat(wildcard.allows(Kind.TIBCO_RV, service("7501"))).isTrue(),
                () -> assertThat(wildcard.allows(Kind.TIBCO_RV, service("8500"))).isFalse(),
                () -> assertThat(exact.allows(Kind.TCP, Target.ofLookup("tibrv"))).as("never a host").isFalse());
    }

    @Test
    void refusesARendezvousTransportAsAnUnreachableDaemonWouldBeReported() {
        final Throwable refusal = Refusals.forCall(Kind.TIBCO_RV, service("7500"));

        assertThat(refusal).isInstanceOf(IOException.class).hasMessage("tibrv:7500: " + Refusals.REFUSED);
    }
}
