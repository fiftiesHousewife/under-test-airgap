package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Lend;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.Type;
import tools.jackson.databind.json.JsonMapper;

class RulesFileTest {

    private static final Path SCHEMA = Paths.get("../../schema/airgap-explorer-rules.schema.json");

    @Test
    @DisplayName("The rules file of an endpoint matches its schema")
    void matchesItsSchema(@TempDir final Path folder) throws IOException {
        final Path file = folder.resolve("lend.rules.json");
        RulesFile.write(file, "Lend.create", new RulesFile.Found(new RuleReading(WalkFixtures.walker())
                .of(WalkFixtures.walker()
                        .paths(Type.getInternalName(Lend.class), "create", "(Ljava/lang/String;)Ljava/util/List;")),
                Collections.singletonList("m_branch.name length: 100 by the annotations, 80 by the catalog"),
                Collections.singletonList("Lend.create(Ljava/lang/String;)Ljava/util/List; stopped at 40000 paths")));
        final String schema = new String(Files.readAllBytes(SCHEMA), StandardCharsets.UTF_8);
        assertThat(SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema)
                .validate(new JsonMapper().readTree(file.toFile()))).isEmpty();
    }
}
