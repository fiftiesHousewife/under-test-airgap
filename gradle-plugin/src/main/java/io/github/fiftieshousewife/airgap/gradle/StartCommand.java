package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.localstart.ProfileFile;
import io.github.fiftieshousewife.airgap.shared.AgentCommandLine;
import io.github.fiftieshousewife.airgap.shared.ReportFiles;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The command the local-start loop runs: the start task's own, as Gradle would run it, with the agent made to refuse
// whatever mode the build asks for and to report in the loop's folder, where the loop writes the schemas the agent may
// run, then the loop's arguments and the folder of its local profile. A start task that
// doesn't run with the agent can't be used: its starts would report nothing, and look clean.
final class StartCommand {

    private static final Pattern MODE_AND_RUN = Pattern.compile("(?<=[=;])(mode|run)=[^;]*;?");
    private static final Pattern REPORT = Pattern.compile("(?<=[=;])report=[^;]*");

    private StartCommand() {
    }

    // commandLine: the start task's, with the java program first (see JavaProgram)
    // folder: the loop's folder, which holds its report, its local profile and its schemas
    static List<String> of(final List<String> commandLine, final List<String> arguments, final File folder) {
        final List<String> command = new ArrayList<>();
        boolean guarded = false;
        for (final String part : commandLine) {
            final boolean agent = part.startsWith("-javaagent:") && part.contains("airgap-agent");
            guarded |= agent;
            command.add(agent ? refusing(part, folder) : part);
        }
        if (!guarded) {
            throw new IllegalStateException("airgap: the start task doesn't run with the airgap agent, so the loop"
                    + " can't see what it reaches; apply the plugin, and don't set guardJavaExec = false");
        }
        command.addAll(arguments);
        command.add(ProfileFile.argument(folder));
        return command;
    }

    private static String refusing(final String agent, final File folder) {
        final String report = "report=" + new File(folder, ReportFiles.REPORT).getAbsolutePath();
        AgentCommandLine.requireOneSetting(report);
        final String withoutModeAndRun = MODE_AND_RUN.matcher(REPORT.matcher(agent)
                .replaceAll(Matcher.quoteReplacement(report))).replaceAll("");
        return (withoutModeAndRun.endsWith(";") ? withoutModeAndRun : withoutModeAndRun + ";")
                + String.join(";", AgentCommandLine.LOCAL_START);
    }
}
