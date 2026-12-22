package io.github.fiftieshousewife.airgap.agent.jvmsettings;

import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.agentapi.text.SecretNames;
import io.github.fiftieshousewife.airgap.agentapi.text.Secrets;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.TreeSet;

// One line of the JVM's settings: each locale as its language tag, the time zone's id, the charset's name, and each
// system property by name, in name order, with its value; one whose name is a secret's, or whose value holds
// credentials, is listed as hidden, with no value, so no reader takes a value changed to hide them for the real one
final class SettingsLine {

    private SettingsLine() {
    }

    static Json of(final String request) {
        return settingsInto(new Json().field("id", request));
    }

    static Json settings() {
        return settingsInto(new Json());
    }

    private static Json settingsInto(final Json line) {
        return line.field("locale", Locale.getDefault().toLanguageTag())
                .field("formatLocale", Locale.getDefault(Locale.Category.FORMAT).toLanguageTag())
                .field("displayLocale", Locale.getDefault(Locale.Category.DISPLAY).toLanguageTag())
                .field("timeZone", TimeZone.getDefault().getID())
                .field("charset", Charset.defaultCharset().name())
                .objects("properties", properties(System.getProperties()));
    }

    static List<Json> properties(final Properties all) {
        final List<Json> out = new ArrayList<>();
        for (final String name : new TreeSet<>(all.stringPropertyNames())) {
            final String value = all.getProperty(name);
            final boolean hidden = SecretNames.named(name) || !Secrets.removedFrom(value).equals(value);
            out.add(hidden
                    ? new Json().field("name", name).flag("hidden", true)
                    : new Json().field("name", name).field("value", value));
        }
        return out;
    }
}
