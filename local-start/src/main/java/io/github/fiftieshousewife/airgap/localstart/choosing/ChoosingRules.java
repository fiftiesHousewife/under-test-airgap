package io.github.fiftieshousewife.airgap.localstart.choosing;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The rules the loop chooses a stand-in by: a project's own, in {@link #PROJECT}, then those the loop ships; the
 * first that matches a call wins (schema/airgap-choosing-rules.schema.json).
 */
public final class ChoosingRules {

    public static final String PROJECT = "testing/airgap-choosing-rules.json";
    static final String SHIPPED = "choosing-rules.json";

    private final List<ChoosingRule> rules;

    private ChoosingRules(final List<ChoosingRule> rules) {
        this.rules = Collections.unmodifiableList(rules);
    }

    /**
     * @param root the build's root, which a project's rules are under
     * @return the project's rules, then the loop's own
     * @throws IOException if either can't be read, or isn't as its schema says
     */
    public static ChoosingRules read(final File root) throws IOException {
        final List<ChoosingRule> rules = new ArrayList<>(parsed(TextFiles.readOr(new File(root, PROJECT), "{}"),
                PROJECT));
        rules.addAll(parsed(shippedRules(), SHIPPED));
        return new ChoosingRules(rules);
    }

    ExternalSystem chosenFor(final CallToUnknownSystem call) {
        return rules.stream().filter(rule -> rule.matches(call)).findFirst().map(rule -> rule.systemFor(call))
                .orElse(null);
    }

    private static List<ChoosingRule> parsed(final String text, final String file) throws IOException {
        try {
            final List<ChoosingRule> parsed = new ArrayList<>();
            Values.list(Values.object(JsonText.parse(text), file), "rules").forEach(rule -> parsed.add(
                    ChoosingRule.of(rule)));
            return parsed;
        } catch (IllegalArgumentException wrong) {
            throw new IOException(file + " isn't right: " + wrong.getMessage(), wrong);
        }
    }

    private static String shippedRules() throws IOException {
        try (InputStream in = ChoosingRules.class.getResourceAsStream(SHIPPED)) {
            if (in == null) {
                throw new IOException("the loop's own " + SHIPPED + " is missing from its jar");
            }
            final ByteArrayOutputStream read = new ByteArrayOutputStream();
            final byte[] buffer = new byte[8192];
            for (int count = in.read(buffer); count > 0; count = in.read(buffer)) {
                read.write(buffer, 0, count);
            }
            return new String(read.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
