package io.github.fiftieshousewife.airgap.mavenplugin;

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
        final String jar = agent.getAbsolutePath();
        final List<String> command = new ArrayList<>();
        command.add(java);
        command.add("-Xbootclasspath/a:" + jar);
        command.add("-javaagent:" + jar + "=report=" + report.getAbsolutePath() + ";root=" + root.getAbsolutePath()
                + ";run=application;mode=refuse");
        command.add("-cp");
        command.add(String.join(File.pathSeparator, classPath));
        command.add(mainClass);
        command.addAll(arguments);
        command.add("--spring.config.additional-location=file:" + profileFolder.getAbsolutePath() + File.separator);
        return command;
    }
}
