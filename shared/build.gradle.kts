plugins {
    `java-library`
    id("io.github.fiftieshousewife.java-conventions")
}

// What the build tools' plugins and the local-start loop share: reading and writing JSON, the baseline file, the
// agent's command line, where a project's settings file is, and the names of the report's files. No library of its
// own, and Java 8 bytecode, since each plugin builds these classes into its own jar, to run inside old projects' builds;
// it isn't published on its own.
group = "io.github.fiftieshousewife.airgap"

underTest {
    // Logs nothing: the plugin around it reports.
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
