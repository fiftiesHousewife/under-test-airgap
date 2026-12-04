package io.github.fiftieshousewife.airgap.localstart.choosing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

    private static final List<String> NO_STACK = Collections.emptyList();

    private static List<CallToUnknownSystem> calls() {
        return Arrays.asList(
                new CallToUnknownSystem("host-lookup", "ledger.example.invalid", Arrays.asList(
                        "java.net.InetAddress.getAllByName(InetAddress.java:1)",
                        "org.postgresql.core.PGStream.<init>(PGStream.java:1)"), null, false),
                new CallToUnknownSystem("host-lookup", "news.example.invalid", NO_STACK, null, false),
                new CallToUnknownSystem("tcp", "orders.example.invalid:1521", NO_STACK, null, false),
                new CallToUnknownSystem("host-lookup", "rates.example.invalid", Collections.singletonList(
                        "sun.net.www.protocol.http.HttpURLConnection.connect(HttpURLConnection.java:1)"),
                        "rates.url", false),
                new CallToUnknownSystem("host-lookup", "feed.example.invalid", NO_STACK, null, true));
    }

    private static Choosing choosing(final Path root, final String automatic) throws IOException {
        return Choosing.builder().root(root.toFile()).folder(root.resolve("loop").toFile())
                .settings(LocalStartSettings.parse("{\"automatic\": \"" + automatic + "\"}", root.toFile())).build();
    }

    private static List<String> described(final List<ExternalSystem> systems) {
        return systems.stream().map(system -> system.getId() + " " + system.getAddresses() + " "
                + system.getApproach() + " " + system.getSchema() + " " + system.getChosenBy())
                .collect(Collectors.toList());
    }

    private static void keep(final Path root, final String file, final String json) throws IOException {
        Files.createDirectories(root.resolve("testing"));
        Files.write(root.resolve(file), json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void choosesByTheLoopsOwnRules(@TempDir final Path root) throws IOException {
        assertThat(described(Choosing.chosenFor(ChoosingRules.read(root.toFile()), calls()))).containsExactly(
                "db-ledger.example.invalid [ledger.example.invalid:5432,"
                        + " jdbc:postgresql://ledger.example.invalid:5432/] h2-in-dialect infer loop: postgresql by"
                        + " its driver",
                "db-orders.example.invalid [orders.example.invalid:1521,"
                        + " jdbc:oracle:thin:@//orders.example.invalid:1521/] h2-in-dialect infer loop: oracle by its"
                        + " port",
                "service-rates.example.invalid [http://rates.example.invalid:80] recorded-responses null loop: an"
                        + " HTTP client's call, its address in a setting",
                "kept-feed.example.invalid [feed.example.invalid] keep-refused null loop: the application was ready"
                        + " without it");
    }

    @Test
    void aProjectsRuleComesFirstAndOneNotAsItsSchemaSaysIsRefused(@TempDir final Path root) throws IOException {
        keep(root, ChoosingRules.PROJECT, "{\"rules\": [{\"when\": {\"host\": \"*.example.invalid\", \"kinds\":"
                + " [\"tcp\"]}, \"choose\": {\"approach\": \"keep-refused\"}, \"why\": \"ours\"}]}");
        final List<String> chosen = described(Choosing.chosenFor(ChoosingRules.read(root.toFile()), calls()));
        final Path wrong = root.resolve("wrong");
        keep(wrong, ChoosingRules.PROJECT, "{\"rules\": [{\"when\": {\"colour\": \"red\"}, \"choose\": {}}]}");
        assertAll(
                () -> assertThat(chosen).contains("kept-orders.example.invalid [orders.example.invalid:1521]"
                        + " keep-refused null loop: ours"),
                () -> assertThatThrownBy(() -> ChoosingRules.read(wrong.toFile())).isInstanceOf(IOException.class)
                        .hasMessageContaining(ChoosingRules.PROJECT).hasMessageContaining("colour"));
    }

    @Test
    void offChoosesNothingProposeOnlyWritesApplyAddsWithoutReplacingAPersonsEdit(@TempDir final Path root)
            throws IOException {
        final File chosen = root.resolve(LocalStartSettings.CHOSEN).toFile();
        keep(root, LocalStartSettings.CHOSEN, "{\"systems\": [{\"id\": \"db-orders.example.invalid\", \"addresses\":"
                + " [\"orders.example.invalid:1521\"], \"approach\": \"keep-refused\"}]}");
        final List<ExternalSystem> applied = choosing(root, "apply").choose(calls());
        assertAll(
                () -> assertThat(choosing(root, "off").choose(calls())).isEmpty(),
                () -> assertThat(choosing(root, "propose").choose(calls())).isEmpty(),
                () -> assertThat(root.resolve("loop").resolve(ChosenFile.PROPOSED)).exists(),
                () -> assertThat(applied).hasSize(4),
                () -> assertThat(chosen).exists(),
                () -> assertThat(LocalStartSettings.read(root.toFile()).getSystems()).extracting(
                        ExternalSystem::getApproach).startsWith("keep-refused", "h2-in-dialect"));
    }
}
