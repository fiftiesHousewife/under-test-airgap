plugins {
    `java-library`
    id("io.github.fiftieshousewife.java-conventions")
}

// The dialect flippers: what lets an application written for one database run on H2 standing in for it, under the
// local-start loop. Each dialect's rules are data (a pack of SQL run on each new stand-in database, statement
// rewrites, and statements skipped), and the engine applies them to each statement before H2 sees it. No library of
// its own, Java 8 bytecode, and no java.sql types: the agent carries it, on the bootstrap class path, where JDBC is
// reached through the application's own class loader. Each rule has a contract case in src/test/resources/cases/,
// run against H2 in the dialect's mode.
group = "io.github.fiftieshousewife.airgap"

underTest {
    logging = false
}

dependencies {
    compileOnly(libs.spotbugs.annotations)
    testImplementation(libs.h2)
    testCompileOnly(libs.spotbugs.annotations)
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}
