package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.sql.Connection;
import java.util.Properties;
import org.junit.jupiter.api.Test;

// Whoever opens a stand-in database first, each caller logs in whatever user and password it gives: a migration tool
// with none, then the application with its own.
@SuppressFBWarnings(value = "HARD_CODE_PASSWORD", justification = "A made-up password the stand-in must ignore")
class LoginTest {

    @Test
    void eachCallerLogsInWhateverItGives() throws Exception {
        final H2StandIns standIns = new H2StandIns(LoginTest.class.getClassLoader(), Dialect.named("postgresql", null));
        final Properties application = new Properties();
        application.setProperty("user", "orders");
        application.setProperty("password", "secret");
        try (Connection first = (Connection) standIns.connect("login", new Properties());
                Connection second = (Connection) standIns.connect("login", application)) {
            assertThat(second.getMetaData().getUserName()).isEqualTo(first.getMetaData().getUserName());
        }
    }
}
