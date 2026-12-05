package io.github.fiftieshousewife.airgap.localstart.fortesting;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

// The Java source of <Application>ForTesting, from its template: start(...) launches the Spring Boot application with
// each stand-in in airgap-for-testing.properties as a command-line argument, and with the arguments local start used
// when it is given none; main calls it. A run without the agent prints one line saying it isn't guarded.
final class ForTestingSource {

    static final String SUFFIX = "ForTesting";
    static final String STAND_INS = "airgap-for-testing.properties";
    private static final String TEMPLATE = "ForTesting.java.template";

    private ForTestingSource() {
    }

    static String of(final String mainClass, final List<String> arguments) throws IOException {
        final int dot = mainClass.lastIndexOf('.');
        return templateText().replace("{{package}}", dot < 0 ? "" : "package " + mainClass.substring(0, dot) + ";\n\n")
                .replace("{{simple}}", mainClass.substring(dot + 1)).replace("{{arguments}}", quoted(arguments));
    }

    private static String templateText() throws IOException {
        try (InputStream in = ForTestingSource.class.getResourceAsStream(TEMPLATE)) {
            if (in == null) {
                throw new IOException("airgap: the ForTesting template is missing from the jar");
            }
            try (BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                return lines.lines().collect(Collectors.joining("\n", "", "\n"));
            }
        }
    }

    private static String quoted(final List<String> arguments) {
        return arguments.stream().map(argument -> "\"" + argument.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
                .collect(Collectors.joining(", "));
    }
}
