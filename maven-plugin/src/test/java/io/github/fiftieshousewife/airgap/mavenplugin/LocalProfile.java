package io.github.fiftieshousewife.airgap.mavenplugin;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

// The local profile the loop writes, as the goal's test applications read it: from the folder the start command names.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The profile the loop wrote, which the start names")
final class LocalProfile {

    private static final String PROFILE_FOLDER = "--spring.config.additional-location=file:";

    private LocalProfile() {
    }

    // Returns where the rates service is: rates.url from the profile, or else the real service's address
    static String ratesUrl(final String... arguments) throws IOException {
        return setting("rates.url", "https://rates.example.invalid/api", arguments);
    }

    // Returns the profile's setting, or the default if the profile or the setting isn't there
    static String setting(final String name, final String otherwise, final String... arguments) throws IOException {
        final Properties profile = new Properties();
        for (final String argument : arguments) {
            final File file = argument.startsWith(PROFILE_FOLDER)
                    ? new File(argument.substring(PROFILE_FOLDER.length()), "application-local.properties") : null;
            if (file != null && file.isFile()) {
                try (InputStream in = new FileInputStream(file)) {
                    profile.load(in);
                }
            }
        }
        return profile.getProperty(name, otherwise);
    }
}
