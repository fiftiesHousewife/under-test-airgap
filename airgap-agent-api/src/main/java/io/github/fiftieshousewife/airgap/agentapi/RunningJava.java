package io.github.fiftieshousewife.airgap.agentapi;

import java.io.File;

/** The java program of the JVM the build tool runs on, for a start that names no other. */
public final class RunningJava {

    private RunningJava() {
    }

    /** @return the path of this JVM's {@code java} */
    public static String program() {
        return new File(System.getProperty("java.home"), "bin" + File.separator + "java").getAbsolutePath();
    }
}
