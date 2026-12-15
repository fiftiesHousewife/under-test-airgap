package io.github.fiftieshousewife.airgap.agent.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.io.IOException;
import org.junit.jupiter.api.Test;

// A redirect reads its stubs on the class path through the loader it is given, once, and sends each connection to the
// database its line names, else to the one the connection asks for.
class RedirectTest {

    private static final ClassLoader LOADER = RedirectTest.class.getClassLoader();

    private static Redirect of(final String stubs, final String database) throws IOException {
        return new Redirect(Dialect.named("postgresql", null), stubs, database);
    }

    @Test
    void readsItsStubsOnTheClassPathOnceAndSendsEachConnectionToItsDatabase() throws IOException {
        final Redirect redirect = of("classpath:airgap/billing/stubs.txt", "billing");
        final Dialect first = redirect.rules(LOADER);
        assertAll(
                () -> assertThat(first.getStubs().of("total")).isNotNull(),
                () -> assertThat(redirect.rules(null)).isSameAs(first),
                () -> assertThat(redirect.databaseFor("tenants")).isEqualTo("billing"),
                () -> assertThat(of(null, null).databaseFor("tenants")).isEqualTo("tenants"));
    }

    @Test
    void namesStubsThatArentOnTheClassPath() throws IOException {
        final Redirect redirect = of("classpath:airgap/none/stubs.txt", null);
        assertThatThrownBy(() -> redirect.rules(LOADER)).hasMessageContaining("airgap/none/stubs.txt aren't on");
    }
}
