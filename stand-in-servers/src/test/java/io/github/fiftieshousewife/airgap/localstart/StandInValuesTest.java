package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A database whose approach is in-process-server gets an in-memory H2 database in the mode of the one it stands in
// for, with H2's driver and, for Spring's data source, a schema made from the entities; what a person names wins.
class StandInValuesTest {

    private static Map<String, StandIn> firstPass(final Path root, final String system) throws IOException {
        return new StandIns(LocalStartSettings.parse("{\"systems\": [" + system + "]}", root.toFile())).firstPass();
    }

    @Test
    void standsInForADatabaseWithH2InItsMode(@TempDir final Path root) throws IOException {
        final Map<String, StandIn> postgres = firstPass(root, "{\"id\": \"orders\", \"addresses\": "
                + "[\"jdbc:postgresql://db.example.invalid:5432/orders\"], \"approach\": \"in-process-server\", "
                + "\"settings\": [\"spring.datasource.url\"]}");
        final Map<String, StandIn> own = firstPass(root, "{\"id\": \"billing\", \"addresses\": "
                + "[\"jdbc:sqlserver://db.example.invalid\"], \"approach\": \"in-process-server\", "
                + "\"settings\": [\"billing.jdbc.url\"]}");
        assertAll(
                () -> assertThat(postgres.get("spring.datasource.url").getValue())
                        .isEqualTo("jdbc:h2:mem:orders;DB_CLOSE_DELAY=-1;MODE=PostgreSQL"),
                () -> assertThat(postgres.get("spring.datasource.driver-class-name").getValue())
                        .isEqualTo("org.h2.Driver"),
                () -> assertThat(postgres.get("spring.jpa.hibernate.ddl-auto").getValue()).isEqualTo("update"),
                () -> assertThat(own.get("billing.jdbc.url").getValue()).endsWith(";MODE=MSSQLServer"),
                () -> assertThat(own.get("billing.jdbc.driver-class-name").getValue()).isEqualTo("org.h2.Driver"),
                () -> assertThat(own).doesNotContainKey("spring.jpa.hibernate.ddl-auto"));
    }

    @Test
    void letsAPersonsChoiceWin(@TempDir final Path root) throws IOException {
        final String system = "{\"id\": \"orders\", \"addresses\": [\"jdbc:h2:tcp://db.example.invalid/orders\"], "
                + "\"approach\": \"in-process-server\", \"settings\": [\"spring.datasource.url\"], \"also\": "
                + "{\"spring.jpa.hibernate.ddl-auto\": \"create-drop\"}}";
        final Map<String, StandIn> named = firstPass(root, system.replace("\"also\"",
                "\"value\": \"jdbc:h2:mem:mine\", \"also\""));
        final Map<String, StandIn> plain = firstPass(root, system);
        final Map<String, StandIn> service = firstPass(root, "{\"id\": \"rates\", \"addresses\": "
                + "[\"https://rates.example.invalid\"], \"approach\": \"in-process-server\", "
                + "\"settings\": [\"r.url\"]}");
        assertAll(
                () -> assertThat(named.get("spring.datasource.url").getValue()).isEqualTo("jdbc:h2:mem:mine"),
                () -> assertThat(plain.get("spring.datasource.url").getValue())
                        .isEqualTo("jdbc:h2:mem:orders;DB_CLOSE_DELAY=-1"),
                () -> assertThat(plain.get("spring.jpa.hibernate.ddl-auto").getValue()).isEqualTo("create-drop"),
                () -> assertThat(service).as("no in-process server for a service, yet").isEmpty());
    }
}
