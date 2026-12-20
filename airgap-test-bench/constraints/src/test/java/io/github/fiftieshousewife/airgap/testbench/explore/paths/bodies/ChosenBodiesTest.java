package io.github.fiftieshousewife.airgap.testbench.explore.paths.bodies;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.choose.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.ChainRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class ChosenBodiesTest {

    @Test
    @DisplayName("A route's handler, named as the routes file holds it, gives the body chosen from its class path")
    void choosesTheBodyForAHandlerByName() throws AnalyzerException, URISyntaxException {
        final ChosenBodies bodies = new ChosenBodies(new ClassPathFiles(Collections.singletonList(
                new File(Loans.class.getProtectionDomain().getCodeSource().getLocation().toURI()))), MethodRuns.NONE);
        final Map<String, Object> example = new LinkedHashMap<>();
        example.put("clientId", 1);
        example.put("submittedOn", 1);
        final Map<String, Object> chosen = new LinkedHashMap<>();
        chosen.put("clientId", 7);
        chosen.put("submittedOn", 20L);
        final Optional<Object> body = bodies.of(Loans.class.getName() + ".create", example,
                        ChainRows.NONE.with("client", 7, Collections.singletonMap("activatedOn", 20)))
                .map(Choice::getBody);
        assertThat(body).contains(chosen);
    }
}
