package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;
import org.junit.jupiter.api.Test;

// A part of a path in braces that no parameter declares is still a path parameter, given a value of its own, beside
// one declared on the path's item through a $ref, so the request sent holds no braces
class UndeclaredPathPartTest {

    private static Operation read() throws IOException {
        try (InputStream in = UndeclaredPathPartTest.class.getResourceAsStream("undeclared-path-part.json");
                Scanner all = new Scanner(in, StandardCharsets.UTF_8.name())) {
            return ApiDocument.operations(all.useDelimiter("\\A").next(), Urls.of("http://localhost:8080/")).get(0);
        }
    }

    @Test
    void fillsAPathPartNoParameterDeclares() throws IOException {
        final Operation operation = read();
        final Map<String, String> values = new HashMap<>();
        values.put("thingId", "3");
        values.put("partId", "4");
        assertAll(
                () -> assertThat(operation.isInPath("partId")).isTrue(),
                () -> assertThat(operation.fields()).containsOnlyKeys("thingId", "partId"),
                () -> assertThat(operation.sent(values).getUrl().getPath()).isEqualTo("/things/3/parts/4"));
    }
}
