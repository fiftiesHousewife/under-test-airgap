package io.github.fiftieshousewife.airgap.localstart.behaviourtests.written;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A value a test's run makes afresh is left out of the rows a test compares by its form: a UUID, a salted password
// hash, a random key; a value a person or the explorer wrote is compared
class ColumnsLeftOutTest {

    @Test
    void comparesAValueThatHasTheFormOfOneARunMakesAfreshByThatForm(@TempDir final Path folder) {
        final ColumnsLeftOut leftOut = ColumnsLeftOut.in(folder.toFile());
        final List<String> values = Arrays.asList("lXFFuCznYwgoops2LXBh", "6c1a3f52-58fb-4c07-9d3f-b8c1c0c1a7e4",
                "$2a$10$66vMY9ipk4zEXnC7rW3V6usMhhtxB/DGvkRprwtiOKB7AzNfgajB2", "Administrator", "ag5bn2",
                "orderreference2024", "ORDER2024REFERENCE", "Short1aB");

        assertThat(values.stream().map(value -> leftOut.formOf("db/jhi_user", "reset_key", value)
                .map(form -> form.code().toString()).orElse("")).collect(Collectors.toList())).containsExactly(
                "org.hamcrest.Matchers.matchesPattern(\"[0-9A-Za-z]{20}\")",
                "org.hamcrest.Matchers.matchesPattern(\"[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}"
                        + "-[0-9a-fA-F]{12}\")",
                "org.hamcrest.Matchers.startsWith(\"$2a$\")", "", "", "", "", "");
    }
}
