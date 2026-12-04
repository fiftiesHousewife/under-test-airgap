package io.github.fiftieshousewife.airgap.agent.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// A data source's URL, read from its getters: written in its driver's form from the server, port and database it was
// set to, as a pool sets it, or else the URL it was given; none if it names neither. Its user goes with it.
class DataSourceUrlsTest {

    // A data source set by setters, as jTDS's is: no URL of its own, its server type 2 being Sybase
    public static final class BySetters {
        public String getServerName() {
            return "db.example.invalid";
        }

        public int getPortNumber() {
            return 5000;
        }

        public String getDatabaseName() {
            return "orders";
        }

        public int getServerType() {
            return 2;
        }

        public String getUser() {
            return "app";
        }
    }

    // A data source given its URL
    public static final class ByUrl {
        public String getURL() {
            return "jdbc:oracle:thin:@//db.example.invalid:1521/hr";
        }
    }

    @Test
    void readsTheUrlFromTheServerItWasSetToOrTheUrlItWasGiven() {
        assertAll(
                () -> assertThat(DataSourceUrls.of(new BySetters()))
                        .isEqualTo("jdbc:jtds:sybase://db.example.invalid:5000/orders"),
                () -> assertThat(DataSourceUrls.of(new ByUrl()))
                        .isEqualTo("jdbc:oracle:thin:@//db.example.invalid:1521/hr"),
                () -> assertThat(DataSourceUrls.of(new Object())).isNull(),
                () -> assertThat(DataSourceUrls.login(new BySetters()).getProperty("user")).isEqualTo("app"),
                () -> assertThat(DataSourceUrls.login(new ByUrl())).isEmpty());
    }
}
