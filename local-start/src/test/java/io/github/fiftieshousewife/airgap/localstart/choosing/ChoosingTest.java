package io.github.fiftieshousewife.airgap.localstart.choosing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChoosingTest {

    private static List<CallToUnknownSystem> calls(final Path root) {
        return Arrays.asList(new CallToUnknownSystem("host-lookup", "ledger.example.invalid", Arrays.asList(
                        "java.net.InetAddress.getAllByName(InetAddress.java:1)",
                        "org.postgresql.core.PGStream.<init>(PGStream.java:1)")),
                new CallToUnknownSystem("host-lookup", "news.example.invalid", Collections.emptyList()),
                new CallToUnknownSystem("host-lookup", "orders.example.invalid", Collections.emptyList()),
                new CallToUnknownSystem("tcp", "orders.example.invalid:1521", Collections.emptyList()));
    }

    private static Choosing choosing(final Path root, final String automatic) throws IOException {
        return Choosing.builder().root(root.toFile()).folder(root.resolve("loop").toFile())
                .settings(LocalStartSettings.parse("{\"automatic\": \"" + automatic + "\"}", root.toFile())).build();
    }

    private static String ids(final List<ExternalSystem> systems) {
        return systems.stream().map(system -> system.getId() + " " + system.getAddresses() + " "
                + system.getApproach() + " " + system.getSchema() + " " + system.getChosenBy()).collect(Collectors.joining("; "));
    }

    @Test
    void choosesADatabaseByItsPortOrItsDriverAndLeavesTheRest(@TempDir final Path root) throws IOException {
        assertThat(ids(Choosing.chosenFor(calls(root)))).isEqualTo(
                "db-ledger.example.invalid [ledger.example.invalid:5432] h2-in-dialect infer loop: postgresql by its"
                        + " driver; db-orders.example.invalid [orders.example.invalid:1521] h2-in-dialect infer loop:"
                        + " oracle by its port");
    }

    @Test
    void offChoosesNothingProposeOnlyWritesApplyAddsWithoutReplacingAPersonsEdit(@TempDir final Path root)
            throws IOException {
        final File chosen = root.resolve(LocalStartSettings.CHOSEN).toFile();
        Files.createDirectories(root.resolve("testing"));
        Files.write(chosen.toPath(), ("{\"systems\": [{\"id\": \"db-orders.example.invalid\", \"addresses\":"
                + " [\"orders.example.invalid:1521\"], \"approach\": \"keep-refused\"}]}")
                .getBytes(StandardCharsets.UTF_8));
        final List<ExternalSystem> applied = choosing(root, "apply").choose(calls(root));
        assertAll(
                () -> assertThat(choosing(root, "off").choose(calls(root))).isEmpty(),
                () -> assertThat(choosing(root, "propose").choose(calls(root))).isEmpty(),
                () -> assertThat(root.resolve("loop").resolve(ChosenFile.PROPOSED)).exists(),
                () -> assertThat(applied).hasSize(2),
                () -> assertThat(LocalStartSettings.read(root.toFile()).getSystems()).extracting(
                        ExternalSystem::getApproach).containsExactly("keep-refused", "h2-in-dialect"));
    }
}
