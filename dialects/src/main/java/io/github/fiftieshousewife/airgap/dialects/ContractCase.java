package io.github.fiftieshousewife.airgap.dialects;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Getter;

// One contract case for a dialect's rule, read from a .case file (see CaseRunner): what the stand-in database has
// first (-- given), the statement as the application sends it (-- run), what the rules make of it (-- becomes, or
// -- after error <code> becomes; SKIPPED for a statement skipped), and what a query then answers (-- then, its last
// statement the query; -- gives, one value of the first column a line). Statements in a section end with a line
// holding only /.
@Getter
final class ContractCase {

    static final String SKIPPED = "SKIPPED";
    private static final Pattern AFTER_ERROR = Pattern.compile("after error (\\d+) becomes");

    private final String name;
    private final List<String> given;
    private final String run;
    private final String becomes;
    private final int afterError;
    private final List<String> then;
    private final List<String> gives;

    private ContractCase(final String name, final Map<String, String> sections) {
        this.name = name;
        this.given = RuleFiles.statements(sections.getOrDefault("given", ""));
        this.run = sections.getOrDefault("run", "").trim();
        final String errorKey = sections.keySet().stream().filter(key -> AFTER_ERROR.matcher(key).matches())
                .findFirst().orElse(null);
        final Matcher error = errorKey == null ? null : AFTER_ERROR.matcher(errorKey);
        this.afterError = error != null && error.matches() ? Integer.parseInt(error.group(1)) : 0;
        final String expected = errorKey == null ? sections.get("becomes") : sections.get(errorKey);
        this.becomes = expected == null ? null : expected.trim();
        this.then = RuleFiles.statements(withLastEnded(sections.getOrDefault("then", "")));
        this.gives = lines(sections.getOrDefault("gives", ""));
    }

    static ContractCase read(final Path file) throws IOException {
        final Map<String, String> sections = new LinkedHashMap<>();
        String section = null;
        final StringBuilder text = new StringBuilder();
        for (final String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (line.startsWith("-- ")) {
                if (section != null) {
                    sections.put(section, text.toString());
                }
                section = line.substring(3).trim();
                text.setLength(0);
            } else if (!line.startsWith("#")) {
                text.append(line).append('\n');
            }
        }
        if (section != null) {
            sections.put(section, text.toString());
        }
        return new ContractCase(String.valueOf(file.getFileName()).replace(".case", ""), sections);
    }

    // The section's last statement needs no /
    private static String withLastEnded(final String text) {
        return text.trim().isEmpty() || text.trim().endsWith("\n/") || "/".equals(text.trim()) ? text : text + "/\n";
    }

    private static List<String> lines(final String text) {
        final List<String> lines = new ArrayList<>();
        for (final String line : text.split("\n")) {
            if (!line.trim().isEmpty()) {
                lines.add(line.trim());
            }
        }
        return Collections.unmodifiableList(lines);
    }
}
