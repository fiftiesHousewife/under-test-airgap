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
    private static final Pattern JAVA_MAIL_HOST = Pattern.compile("(mail\\.smtps?)\\.host$");
    private static final Pattern SPRING_MAIL_HOST = Pattern.compile("(?:^|\\.)mail\\.host$");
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
     * @param host a setting that holds only a mail server's host
     * @return the setting beside it that JavaMail reads the hosts it trusts the certificate of from, as
     *     spring.mail.properties.mail.smtp.ssl.trust is beside spring.mail.host and mail.smtp.ssl.trust beside
     *     mail.smtp.host; null for a host setting of another form, which the system's own settings may name
     */
    public static String trustBeside(final String host) {
        final Matcher javaMail = JAVA_MAIL_HOST.matcher(host);
        if (javaMail.find()) {
            return host.substring(0, javaMail.start()) + javaMail.group(1) + ".ssl.trust";
        }
        final Matcher spring = SPRING_MAIL_HOST.matcher(host);
        return spring.find() ? host.substring(0, host.length() - "mail.host".length())
                + "mail.properties.mail.smtp.ssl.trust" : null;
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
