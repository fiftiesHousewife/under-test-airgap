package io.github.fiftieshousewife.airgap.agent.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// Oracle's, Microsoft SQL Server's and jConnect's own URL forms give their host and port, lower-cased, and the
// database, with the driver's default port where one is left out, so the loop's redirects can find them.
class VendorUrlsTest {

    @Test
    void readsOraclesForms() {
        assertAll(
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:oracle:thin:@//DB.example.invalid:1522/ORCLPDB1"))
                        .containsExactly("db.example.invalid:1522", "ORCLPDB1"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:oracle:thin:@db.example.invalid:1521:XE"))
                        .containsExactly("db.example.invalid:1521", "XE"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:oracle:thin:scott/tiger@//db.example.invalid/hr"))
                        .containsExactly("db.example.invalid:1521", "hr"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:oracle:thin:@(DESCRIPTION=(ADDRESS=(PROTOCOL=TCP)"
                        + "(HOST=db.example.invalid)(PORT=1530))(CONNECT_DATA=(SERVICE_NAME=sales.example)))"))
                        .containsExactly("db.example.invalid:1530", "sales_example"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:oracle:thin:@db.example.invalid/hr"))
                        .containsExactly("db.example.invalid:1521", "hr"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:oracle:thin:@tnsalias")).isEmpty());
    }

    @Test
    void readsSqlServersAndJconnectsForms() {
        assertAll(
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:sqlserver://db.example.invalid:1433;databaseName="
                        + "Orders;encrypt=false")).containsExactly("db.example.invalid:1433", "Orders"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:sqlserver://DB.example.invalid\\SQLEXPRESS;"
                        + "database=shop")).containsExactly("db.example.invalid:1433", "shop"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:sqlserver://;serverName=db.example.invalid;"
                        + "portNumber=1500;databaseName=x")).containsExactly("db.example.invalid:1500", "x"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:sybase:Tds:db.example.invalid:5000/pubs2?a=b"))
                        .containsExactly("db.example.invalid:5000", "pubs2"),
                () -> assertThat(JdbcUrls.addressAndDatabase("jdbc:sybase:Tds:db.example.invalid")).isEmpty());
    }
}
