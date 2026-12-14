package io.github.fiftieshousewife.airgap.localstart.settings;

import java.util.Arrays;
import java.util.regex.Matcher;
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
    private static final Pattern HOST_WORD = Pattern.compile("(?i)host(?:name)?$");
    private static final Pattern PORT = Pattern.compile("(?:^|[._-])(?i:port)$|[a-z0-9]Port$");
    private static final String[][] FETCHERS = {
        {"spring.cloud.config.", "spring.cloud.config.enabled"}, {"spring.cloud.vault.", "spring.cloud.vault.enabled"},
        {"spring.cloud.consul.", "spring.cloud.consul.enabled"}, {"eureka.client.", "eureka.client.enabled"}};

    private SettingNames() {
    }

    // Whether the setting holds only a host
    public static boolean isHost(final String name) {
        return HOST.matcher(name).find();
    }

    // Whether the setting holds only a port
    public static boolean isPort(final String name) {
        return PORT.matcher(name).find();
    }

    /**
     * @param host a setting that holds only a host
     * @return the setting beside it that holds the port, as spring.mail.port is beside spring.mail.host
     */
    public static String portBeside(final String host) {
        final Matcher end = HOST_WORD.matcher(host);
        if (!end.find()) {
            return host;
        }
        final String word = end.group();
        final String port = word.chars().noneMatch(Character::isLowerCase) ? "PORT"
                : Character.isUpperCase(word.charAt(0)) ? "Port" : "port";
        return host.substring(0, end.start()) + port;
    }

    /**
     * @param setting a setting's name
     * @return the setting that turns off what is fetched by the setting given, or null if none is
     */
    public static String offSwitch(final String setting) {
        return setting == null ? null : Arrays.stream(FETCHERS).filter(fetcher -> setting.startsWith(fetcher[0]))
                .map(fetcher -> fetcher[1]).findFirst().orElse(null);
    }
}
