package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

public class Tagged {

    public String create(final String text) {
        if (JsonParser.parseString(text).getAsJsonObject().has("legacyCode")) {
            throw new IllegalArgumentException("legacy.code.not.taken");
        }
        checkRef(new Gson().fromJson(text, Reference.class));
        return text;
    }

    private static void checkRef(final Reference read) {
        if (read.ref != null && read.ref < 0) {
            throw new IllegalArgumentException("ref.negative");
        }
    }

    @SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "Gson writes it, reading the body")
    static final class Reference {
        Long ref;
    }
}
