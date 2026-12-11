package io.github.fiftieshousewife.airgap.dialects.cases;

import io.github.fiftieshousewife.airgap.dialects.RuleFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Getter;

// One contract case for a dialect's rule, read from a .case file (see CaseRunner): what the stand-in database has
// first (-- given), the statement as the application sends it (-- run), what the rules make of it (-- becomes, or
// -- after error <code> becomes; SKIPPED for a statement skipped), and what a query then answers (-- then, its last
// statement the query; -- gives, one value of the first column a line). A case that checks what only the stand-in
// holds, such as counts of what a real database's installation made, says -- stand-in only, with why below it, and
// the comparison with a real database leaves it out. Statements in a section end with a line holding only /.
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
    private final boolean standInOnly;

    private ContractCase(final String name, final Map<String, String> sections) {
        this.name = name;
        this.given = RuleFiles.statements(sections.getOrDefault("given", ""));
        this.run = sections.getOrDefault("run", "").trim();
        final Matcher error = sections.keySet().stream().map(AFTER_ERROR::matcher).filter(Matcher::matches)
                .findFirst().orElse(null);
        this.afterError = error == null ? 0 : Integer.parseInt(error.group(1));
        this.becomes = trimmed(sections.get(error == null ? "becomes" : error.group()));
        this.then = RuleFiles.statements(withLastEnded(sections.getOrDefault("then", "")));
        this.gives = lines(sections.getOrDefault("gives", ""));
        this.standInOnly = sections.containsKey("stand-in only");
    }

    static ContractCase read(final Path file) throws IOException {
        final Map<String, StringBuilder> sections = new LinkedHashMap<>();
        StringBuilder text = new StringBuilder();
        for (final String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (line.startsWith("-- ")) {
                text = new StringBuilder();
                sections.put(line.substring(3).trim(), text);
            } else if (!line.startsWith("#")) {
                text.append(line).append('\n');
            }
        }
        final Map<String, String> read = new LinkedHashMap<>();
        sections.forEach((section, body) -> read.put(section, body.toString()));
        return new ContractCase(String.valueOf(file.getFileName()).replace(".case", ""), read);
    }

    // Whether the rules made of the statement what the case says, if it says
    boolean becameAsSaid(final String became) {
        return becomes == null || becomes.equals(became);
    }

    // Whether the query answered what the case says, if it says
    boolean gaveAsSaid(final List<String> answer) {
        return gives.isEmpty() || gives.equals(answer);
    }

    private static String trimmed(final String text) {
        return text == null ? null : text.trim();
    }

    // The section's last statement needs no /
    private static String withLastEnded(final String text) {
        final String trimmed = text.trim();
        return trimmed.isEmpty() || trimmed.endsWith("\n/") || "/".equals(trimmed) ? text : text + "/\n";
    }

    private static List<String> lines(final String text) {
        return Collections.unmodifiableList(Arrays.stream(text.split("\n")).map(String::trim)
                .filter(line -> !line.isEmpty()).collect(Collectors.toList()));
    }
}
