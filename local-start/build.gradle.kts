plugins {
    `java-library`
    id("io.github.fiftieshousewife.java-conventions")
}

// The local-start loop's core: start the application under the agent, stand in for each system a start reaches, and
// start again. No library of its own, and Java 8 bytecode, since the Gradle plugin and the Maven plugin each build its
// classes into their own jar, to run inside old projects' builds; it isn't published on its own.
group = "io.github.fiftieshousewife.airgap"

underTest {
    // Logs nothing: the build tool's plugin around it reports what the loop did.
    logging = false
}

dependencies {
    compileOnly(libs.spotbugs.annotations)
    testCompileOnly(libs.spotbugs.annotations)
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}
