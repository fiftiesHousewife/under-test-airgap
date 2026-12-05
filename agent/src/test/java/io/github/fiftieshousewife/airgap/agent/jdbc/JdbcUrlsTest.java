package io.github.fiftieshousewife.airgap.agent.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// A JDBC URL's host and port, as the loop's redirects name them, and the database it asks for: however the
// application built it, and whatever follows the database's name; a host or port left out is the driver's default.
class JdbcUrlsTest {

    @Test
    void readsTheAddressAndTheDatabase() {
        assertAll(
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:postgresql://DB.prd.example.invalid:5432/fineract_"
                        + "default?ssl=true")).containsExactly("db.prd.example.invalid:5432", "fineract_default"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:mysql://db.example.invalid:3306/orders;a=b"))
                        .containsExactly("db.example.invalid:3306", "orders"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:mysql:///bos?characterEncoding=utf-8"))
                        .containsExactly("localhost:3306", "bos"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:postgresql://db.example.invalid/orders"))
                        .containsExactly("db.example.invalid:5432", "orders"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:mariadb://:3307/shop"))
                        .containsExactly("localhost:3307", "shop"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:other://db.example.invalid/x"))
                        .containsExactly("db.example.invalid:", "x"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:h2:mem:orders")).isEmpty(),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:postgresql://db.example.invalid:5432")).isEmpty(),
                () -> assertThat(JdbcUrls.addressAndDatabase("postgresql://db.example.invalid:5432/x")).isEmpty());
    }

    @Test
    void showsWhereAUrlWasHeadedWithNoUserPasswordOrProperty() {
        assertAll(
                () -> assertThat(headedFor("jdbc:oracle:thin:scott/tiger@//DB.example.invalid:1521/orders"))
                        .isEqualTo("jdbc:oracle://db.example.invalid:1521/orders"),
                () -> assertThat(headedFor("jdbc:postgresql://db.example.invalid/orders?user=a&password=tiger"))
                        .isEqualTo("jdbc:postgresql://db.example.invalid:5432/orders"),
                () -> assertThat(headedFor("jdbc:sqlserver://db.example.invalid;databaseName=orders;password=tiger"))
                        .isEqualTo("jdbc:sqlserver://db.example.invalid:1433/orders"));
    }

    private static String headedFor(final String url) {
        return JdbcUrls.headedFor(url, JdbcUrls.addressAndDatabase(url));
    }
}
