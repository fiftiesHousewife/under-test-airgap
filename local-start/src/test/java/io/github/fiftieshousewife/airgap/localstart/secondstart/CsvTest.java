package io.github.fiftieshousewife.airgap.localstart.secondstart;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

// A CSV file as H2 writes it: quoted fields, quotes doubled, commas and line ends inside quotes, nulls left empty
class CsvTest {

    @Test
    void readsQuotedFieldsAndNulls() {
        assertThat(Csv.rows("\"AIRGAP_ROW\",\"name\",\"note\"\r\n\"1\",\"O\"\"Neil, A\",\n\"2\",,\"two\nlines\"\n"))
                .containsExactly(Arrays.asList("AIRGAP_ROW", "name", "note"), Arrays.asList("1", "O\"Neil, A", null),
                        Arrays.asList("2", null, "two\nlines"));
    }
}
