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
    // The stand-in answers' generator runs on the application's class path, with the application's own Jackson.
    compileOnly(libs.jackson2.databind)
    compileOnly(libs.gson)
    compileOnly(libs.jackson3.databind)
    testImplementation(libs.jackson2.databind)
    testImplementation(libs.gson)
    testImplementation(libs.jackson3.databind)
    testImplementation(libs.jackson2.jsr310)
    testImplementation(libs.jackson2.jdk8)
    testCompileOnly(libs.spotbugs.annotations)
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}
