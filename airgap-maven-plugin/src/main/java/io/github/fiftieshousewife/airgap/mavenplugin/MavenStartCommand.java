package io.github.fiftieshousewife.airgap.mavenplugin;

import io.github.fiftieshousewife.airgap.localstart.ProfileFile;
import io.github.fiftieshousewife.airgap.shared.AgentCommandLine;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

// The command each start runs: the module's main class on its runtime class path, with the agent on the bootstrap
// class path and refusing every call it isn't allowed, reporting where the loop reads; then the loop's arguments and
// the folder of its local profile.
@Builder
final class MavenStartCommand {

    private final String java;
    private final File agent;
    private final File report;
    private final File root;
    private final List<String> classPath;
    private final String mainClass;
    private final List<String> arguments;
    private final File profileFolder;

    List<String> toList() {
        final List<String> command = new ArrayList<>();
        command.add(java);
        command.addAll(AgentCommandLine.builder().jar(agent).report(report).root(root)
                .settings(AgentCommandLine.LOCAL_START).build().arguments());
        command.add("-cp");
        command.add(String.join(File.pathSeparator, classPath));
        command.add(mainClass);
        command.addAll(arguments);
        command.add(ProfileFile.argument(profileFolder));
        return command;
    }
}
