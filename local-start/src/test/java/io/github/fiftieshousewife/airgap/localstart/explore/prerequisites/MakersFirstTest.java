package io.github.fiftieshousewife.airgap.localstart.explore.prerequisites;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A maker further down a chain ranks above the makers that need its rows, and goes first only once none it needs is
// still being made; an endpoint the map names as no maker ranks 0
class MakersFirstTest {

    static final String MAP = "{\"endpoints\": {"
            + "\"GET /loans/{loanId}\": [{\"table\": \"loan\", \"made_by\": [\"POST /loans\"],"
            + " \"needs\": ["
            + "{\"table\": \"client\", \"made_by\": [\"POST /clients\"], \"needs\": []}]}],"
            + "\"GET /clients/{clientId}\": [{\"table\": \"client\", \"made_by\": [\"POST /clients\"],"
            + " \"needs\": []}]}}";

    private static MakersFirst makers() {
        return MakersFirst.of((Map<?, ?>) JsonText.parse(MAP));
    }

    @Test
    void ranksAMakerWhoseRowsAnotherMakerNeedsAboveIt() {
        final MakersFirst makers = makers();
        assertAll(
                () -> assertThat(makers.rank("POST /clients")).isGreaterThan(makers.rank("POST /loans")),
                () -> assertThat(makers.rank("POST /loans")).isPositive(),
                () -> assertThat(makers.rank("GET /loans/{loanId}")).isZero());
    }

    @Test
    void sendsAMakerFirstOnlyOnceTheMakersItNeedsAreDone() {
        final Set<String> making = new HashSet<>(Arrays.asList("POST /clients", "POST /loans"));
        final boolean whileClientsAreMade = makers().goesFirst("POST /loans", making::contains);
        making.remove("POST /clients");
        assertAll(
                () -> assertThat(whileClientsAreMade).isFalse(),
                () -> assertThat(makers().goesFirst("POST /loans", making::contains)).isTrue(),
                () -> assertThat(makers().goesFirst("POST /clients", making::contains)).isFalse());
    }

    // The loan create's own chain needs products, which the chain under a loan's read, found in a later run, lacks
    @Test
    void waitsForTheMakersAMakersOwnChainNeeds() {
        final MakersFirst makers = MakersFirst.of((Map<?, ?>) JsonText.parse(MAP.replace("}}", ", \"POST /loans\":"
                + " [{\"table\": \"product\", \"made_by\": [\"POST /products\"], \"needs\": []}]}}")));
        final Set<String> making = new HashSet<>(Arrays.asList("POST /products", "POST /loans"));
        assertThat(makers.goesFirst("POST /loans", making::contains)).isFalse();
    }

    // A group's loan needs a calendar, but the loan create's own chain shows only a client: a calendar's create,
    // which may never be sendable, doesn't hold back every loan
    @Test
    void waitsOnlyForTheMakersItsOwnChainNeedsWhenItHasOne() {
        final MakersFirst makers = MakersFirst.of((Map<?, ?>) JsonText.parse(MAP.replace("\"needs\": ["
                + "{\"table\": \"client\"", "\"needs\": [{\"table\": \"calendar\", \"made_by\": [\"POST /calendars\"],"
                + " \"needs\": []}, {\"table\": \"client\"").replace("}}", ", \"POST /loans\": [{\"table\":"
                + " \"client\", \"made_by\": [\"POST /clients\"], \"needs\": []}]}}")));
        final Set<String> making = new HashSet<>(Arrays.asList("POST /calendars", "POST /loans"));
        assertThat(makers.goesFirst("POST /loans", making::contains)).isTrue();
    }

    @Test
    void readsTheMapAnEarlierRunWroteInTheFolder(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve(PrerequisiteMap.FILE), MAP.getBytes(StandardCharsets.UTF_8));
        assertAll(
                () -> assertThat(MakersFirst.beside(folder.resolve("routes.jsonl").toFile()).rank("POST /loans"))
                        .isPositive(),
                () -> assertThat(MakersFirst.beside(new File(folder.toFile(), "none/routes.jsonl"))
                        .rank("POST /loans")).isZero(),
                () -> assertThat(MakersFirst.beside(null).goesFirst("POST /loans",
                        Collections.singleton("POST /loans")::contains)).isFalse());
    }
}
