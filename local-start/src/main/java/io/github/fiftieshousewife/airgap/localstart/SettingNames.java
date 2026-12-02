package io.github.fiftieshousewife.airgap.localstart;

import java.util.regex.Pattern;

/**
 * What a setting holds, judged by the last word of its name, separated by {@code .}, {@code _} or {@code -}, or begun
 * with a capital: a host ({@code db.host}, {@code DB_HOSTNAME}, {@code tenantHost}) or a port ({@code db.port},
 * {@code dbPort}). {@code ghost} is neither. And the setting that turns off configuration fetched while Spring
 * starts, by the prefix of the setting that names where from: Spring Cloud Config, Vault, Consul and Eureka.
 */
public final class SettingNames {

    private static final Pattern HOST = Pattern.compile(
            "(?:^|[._-])(?i:host|hostname)$|[a-z0-9](?:Host|HostName|Hostname)$");
    private static final Pattern PORT = Pattern.compile("(?:^|[._-])(?i:port)$|[a-z0-9]Port$");
    private static final String[][] FETCHERS = {
        {"spring.cloud.config.", "spring.cloud.config.enabled"}, {"spring.cloud.vault.", "spring.cloud.vault.enabled"},
        {"spring.cloud.consul.", "spring.cloud.consul.enabled"}, {"eureka.client.", "eureka.client.enabled"}};

    private SettingNames() {
    }

    /** @return whether the setting holds only a host */
    public static boolean isHost(final String name) {
        return HOST.matcher(name).find();
    }

    /** @return whether the setting holds only a port */
    public static boolean isPort(final String name) {
        return PORT.matcher(name).find();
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
