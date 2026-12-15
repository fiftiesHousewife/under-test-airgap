package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static io.github.fiftieshousewife.airgap.localstart.behaviourtests.BehaviourTests.JAVA;
import static io.github.fiftieshousewife.airgap.localstart.behaviourtests.BehaviourTests.RESOURCES;

import java.io.File;

// Where the component written for testing goes. With Gradle, the plugin compiles it as a source set of its own, from
// the folder local start generates it in; with Maven, until its plugin does the same, it goes into src/test, or for a
// person to copy there, with the build file's changes proposed beside it.
enum Layout {

    GENERATED(ForTesting.GENERATED + "/", "java/", "resources/"),
    TEST_SOURCES("", "src/test/java/", "src/test/resources/");

    private final String inProject;
    private final String javaFolder;
    private final String resourcesFolder;

    Layout(final String inProject, final String javaFolder, final String resourcesFolder) {
        this.inProject = inProject;
        this.javaFolder = javaFolder;
        this.resourcesFolder = resourcesFolder;
    }

    static Layout of(final File project) {
        return new File(project, "pom.xml").isFile() ? TEST_SOURCES : GENERATED;
    }

    // The folder, from the project's, that the java and resources folders are in: empty for the project's own
    String folder() {
        return inProject;
    }

    String java() {
        return javaFolder;
    }

    String resources() {
        return resourcesFolder;
    }

    // A generated file's path in the layout: a source under its Java folder, a fixture under its resources folder
    String place(final String path) {
        return path.startsWith(RESOURCES) ? resourcesFolder + path.substring(RESOURCES.length())
                : javaFolder + path.substring(JAVA.length());
    }

    boolean proposesBuildFile() {
        return this == TEST_SOURCES;
    }
}
