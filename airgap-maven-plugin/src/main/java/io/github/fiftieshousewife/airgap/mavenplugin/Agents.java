package io.github.fiftieshousewife.airgap.mavenplugin;

import java.io.File;
import java.util.List;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.plugin.MojoExecutionException;

// The agent's jar, among the plugin's own: Maven resolved it as the plugin's dependency.
final class Agents {

    private Agents() {
    }

    static File jar(final List<Artifact> pluginArtifacts) throws MojoExecutionException {
        for (final Artifact artifact : pluginArtifacts) {
            if ("airgap-agent".equals(artifact.getArtifactId()) && artifact.getFile() != null) {
                return artifact.getFile();
            }
        }
        throw new MojoExecutionException("airgap: the plugin's own airgap-agent jar is missing");
    }
}
