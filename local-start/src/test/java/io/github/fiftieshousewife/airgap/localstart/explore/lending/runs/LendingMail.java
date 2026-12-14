package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import io.github.fiftieshousewife.airgap.localstart.StandIns;
import io.github.fiftieshousewife.airgap.localstart.databases.DatabaseServers;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.servers.Exchanges;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Locale;
import java.util.stream.Collectors;

// The small lending API's mail server, the loop's mail stand-in, started for a run with the local profile the loop
// writes for it in the run's folder, which the API reads its mail server's host and port from
final class LendingMail {

    private static final String SETTINGS = "{\"systems\": [{\"id\": \"mail\", \"addresses\":"
            + " [\"smtp://mail.example.invalid:25\"], \"approach\": \"mail-server\","
            + " \"settings\": [\"lending.mail.host\"]}]}";

    private LendingMail() {
    }

    static StandInServers servedIn(final Path folder) throws IOException {
        final LocalStartSettings settings = LocalStartSettings.parse(SETTINGS, folder.toFile());
        final StandInServers servers = StandInServers.start(settings, Fixtures.of(folder.toFile(), null),
                Exchanges.into(folder.resolve(Exchanges.FILE).toFile(), Clock.systemUTC()));
        Files.write(folder.resolve("application-local.properties"), new StandIns(settings, servers,
                DatabaseServers.none()).firstPass().entrySet().stream().map(setting -> String.format(
                Locale.ROOT, "%s=%s", setting.getKey(), setting.getValue().getValue()))
                .collect(Collectors.toList()), StandardCharsets.UTF_8);
        return servers;
    }
}
