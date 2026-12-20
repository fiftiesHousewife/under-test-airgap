package io.github.fiftieshousewife.airgap.testbench.explore.paths.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.FieldOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.ParsedJson;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.StaticField;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JsonRootsTest {

    @Test
    @DisplayName("An object made from the handler's parameters stands for the body; stored and parsed JSON don't")
    void readsACommandMadeFromTheParametersAsTheBody() {
        final Expression command = FieldOf.of("parsedCommand", CallOf.builder()
                .owner("a/JsonCommand")
                .name("from")
                .descriptor("(Ljava/lang/String;)La/JsonCommand;")
                .arguments(Collections.singletonList(new Parameter(3)))
                .build());
        assertAll(
                () -> assertThat(JsonRoots.isRequest(command)).isTrue(),
                () -> assertThat(JsonRoots.isRequest(FieldOf.of("json", new StaticField("a/Rows", "ROWS")))).isFalse(),
                () -> assertThat(JsonRoots.isRequest(new ParsedJson(new Parameter(3)))).isFalse());
    }
}
