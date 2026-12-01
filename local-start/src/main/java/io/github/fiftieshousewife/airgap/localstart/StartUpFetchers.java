package io.github.fiftieshousewife.airgap.localstart;

// Configuration fetched while Spring starts, by the prefix of the setting that names where from, and the setting that
// turns it off: Spring Cloud Config, Vault, Consul and Eureka.
final class StartUpFetchers {

    private static final String[][] FETCHERS = {
        {"spring.cloud.config.", "spring.cloud.config.enabled"}, {"spring.cloud.vault.", "spring.cloud.vault.enabled"},
        {"spring.cloud.consul.", "spring.cloud.consul.enabled"}, {"eureka.client.", "eureka.client.enabled"}};

    private StartUpFetchers() {
    }

    // The setting that turns off what fetched by the setting given, or null if none did
    static String offSwitch(final String setting) {
        for (final String[] fetcher : FETCHERS) {
            if (setting != null && setting.startsWith(fetcher[0])) {
                return fetcher[1];
            }
        }
        return null;
    }
}
