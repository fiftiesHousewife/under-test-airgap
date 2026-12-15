plugins {
    id("io.github.fiftieshousewife.java-conventions")
}

// The example old services in this folder, run end to end under the agent: each build's report summary must match its
// saved, approved one (example-applications/<example>/approved/). Run with -PapproveExamples to approve the summaries a run makes,
// after reading them. The Gradle examples run through TestKit with this repo's plugin, agent and listener, published
// to the build's local repository; the Maven one runs on the Maven the extension's tests unpack, with the extension.
// Petclinic runs the test bench instead, and its approved file is the schema the loop inferred.
dependencies {
    testImplementation(gradleTestKit())
    testCompileOnly(libs.spotbugs.annotations)
}

tasks.test {
    val repo = rootProject.layout.buildDirectory.dir("integration-repo").get().asFile.toURI().toString()
    val mavenVersion = "3.9.16"
    dependsOn(":airgap-agent:publishAllPublicationsToIntegrationRepository",
        ":airgap-junit:publishAllPublicationsToIntegrationRepository",
        ":airgap-h2:publishAllPublicationsToIntegrationRepository",
        ":airgap-mail-stand-in:publishAllPublicationsToIntegrationRepository",
        ":airgap-gradle-plugin:publishAllPublicationsToIntegrationRepository",
        ":airgap-maven-extension:installForIntegrationTest", ":airgap-maven-extension:unpackMaven3916")
    inputs.files(fileTree(layout.projectDirectory) { include("*/**"); exclude("build/**", "src/**", ".gradle/**") })
        .withPropertyName("examples").withPathSensitivity(PathSensitivity.RELATIVE)
    // The examples run the jars published for them, so a change to any of them runs the examples again
    inputs.files(fileTree(rootProject.layout.buildDirectory.dir("integration-repo")) { include("**/*.jar") },
        fileTree(project(":airgap-maven-extension").layout.buildDirectory.dir("maven-it-repo/io/github/fiftieshousewife")) {
            include("**/*.jar")
        }).withPropertyName("published").withPathSensitivity(PathSensitivity.RELATIVE)
    val javaHome = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(17) }
        .map { it.metadata.installationPath.asFile.absolutePath }
    val examples = layout.projectDirectory.asFile.absolutePath
    val mavenHome = project(":airgap-maven-extension").layout.buildDirectory
        .dir("mavens/$mavenVersion/apache-maven-$mavenVersion").get().asFile.absolutePath
    val mavenRepo = project(":airgap-maven-extension").layout.buildDirectory.dir("maven-it-repo").get().asFile.absolutePath
    val version = project.version.toString()
    val approve = providers.gradleProperty("approveExamples").isPresent
    val testKit = providers.gradleProperty("airgap.testKit").orNull
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOfNotNull(
            testKit?.let { "-Dairgap.testKit=$it" },
            "-Dairgap.examples=$examples",
            "-Dairgap.examples.repo=$repo",
            "-Dairgap.examples.version=$version",
            "-Dairgap.examples.javaHome=${javaHome.get()}",
            "-Dairgap.examples.mavenHome=$mavenHome",
            "-Dairgap.examples.mavenRepo=$mavenRepo",
            "-Dairgap.examples.approve=$approve",
        )
    })
    if (approve) {
        outputs.upToDateWhen { false }
    }
}
