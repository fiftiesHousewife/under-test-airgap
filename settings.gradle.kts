pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
    plugins {
        // The shared code-quality standards (https://github.com/fiftiesHousewife/under-test-java-conventions).
        id("io.github.fiftieshousewife.java-conventions") version "0.9.0"
    }
}

plugins {
    // Where Gradle downloads a JDK if none is installed. Without internet access, switch downloads off
    // (org.gradle.java.installations.auto-download=false) and point Gradle at installed JDKs
    // (org.gradle.java.installations.paths).
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
    }
}

rootProject.name = "under-test-airgap"

fun includeAll(root: String) {
    rootDir.resolve(root).listFiles()?.sorted()?.forEach { dir ->
        if (dir.resolve("build.gradle.kts").isFile) {
            val path = ":$root:${dir.name}"
            include(path)
            project(path).projectDir = dir
        }
    }
}
includeAll("maintainer-tools")
include(":airgap-agent", ":airgap-h2:rules", ":airgap-h2", ":airgap-h2:contracts", ":airgap-mail-stand-in", ":airgap-junit", ":airgap-agent-api", ":airgap-test-bench:base", ":airgap-test-bench:api-document", ":airgap-test-bench:schema-inference", ":airgap-test-bench:stand-in-servers",
        ":airgap-test-bench:constraints", ":airgap-test-bench:api-explorer", ":airgap-test-bench:generated-tests", ":airgap-test-bench:loop", ":airgap-gradle-plugin", ":airgap-maven-extension", ":airgap-maven-plugin", ":example-applications")
