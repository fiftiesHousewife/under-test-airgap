package io.github.fiftieshousewife.airgap.localstart.files;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Each setting is written below why, escaped so no character in it can change or add a setting
class PropertiesTextTest {

    @Test
    void escapesWhatWouldChangeOrAddASetting() {
        final Map<String, String[]> settings = new LinkedHashMap<>();
        settings.put("a key=x", new String[] {" leading\nnext=1", "why it is \u00e9"});
        assertThat(PropertiesText.of("heading", settings)).isEqualTo(
                "# heading\n# why it is \\u00e9\na\\ key\\=x=\\ leading\\nnext=1\n");
    }
}
