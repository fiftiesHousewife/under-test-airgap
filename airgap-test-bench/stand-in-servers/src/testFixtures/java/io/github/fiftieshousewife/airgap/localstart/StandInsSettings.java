package io.github.fiftieshousewife.airgap.localstart;

/**
 * Settings for the stand-ins' tests: a database stood in for by H2 in this JVM, a web service the settings list
 * with no stand-in, and a mail server stood in for in this JVM.
 */
public final class StandInsSettings {

    public static final String SETTINGS = "{\"approach_values\": "
            + "{\"in-process-server\": {\"database\": \"jdbc:h2:mem:{id}\"}},"
            + " \"systems\": [{\"id\": \"orders\", \"addresses\": [\"jdbc:postgresql://db.example.invalid:5432/o\"],"
            + " \"approach\": \"in-process-server\", \"settings\": [\"spring.datasource.url\"],"
            + " \"also\": {\"database\": \"h2\"}},"
            + " {\"id\": \"pricing\", \"addresses\": [\"https://pricing.example.invalid\"]},"
            + " {\"id\": \"mail\", \"addresses\": [\"smtp.example.invalid\"], \"approach\": \"in-process-server\"}]}";

    private StandInsSettings() {
    }
}
