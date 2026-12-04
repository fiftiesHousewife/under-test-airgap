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
    // PIT runs in mutationTests, not check, as the agent's does; CI runs it as a step of its own. The skips, the
    // deferred statements and the back-references decide what reaches H2, so are held as the agent's deciding code is.
    minMutationScore = libs.versions.min.mutation.score.map { it.toInt() }
    mutationTestingInCheck = false
}

dependencies {
    compileOnly(libs.spotbugs.annotations)
    testImplementation(libs.h2)
    testCompileOnly(libs.spotbugs.annotations)
}

tasks.register("mutationTests") {
    group = "verification"
    description = "Runs PIT on the dialects' code, held to min-mutation-score."
    dependsOn(tasks.named("pitest"))
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}

// The H2 fact probes: what H2's own modes do with each dialect's everyday SQL, its transactions and its users,
// measured rather than read from its documentation, before any rule leans on it. Plain JUnit 5 tests compiled to
// Java 8, run on every supported JDK as the agent's own tests are: on JDK 8 with H2's last line for Java 8, so a change
// of H2 shows as a probe failing. -Pairgap.testJdks=25 runs one.
val probes: SourceSet = sourceSets.create("probes")
tasks.named<JavaCompile>(probes.compileJavaTaskName) {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}
dependencies {
    "probesImplementation"(platform(libs.junit5.bom))
    "probesImplementation"(libs.junit5.jupiter.api)
    "probesImplementation"(libs.junit5.jupiter.params)
    "probesImplementation"(libs.assertj.core)
    "probesImplementation"(libs.h2)
    "probesCompileOnly"(libs.spotbugs.annotations)
    "probesRuntimeOnly"("org.junit.jupiter:junit-jupiter-engine")
    "probesRuntimeOnly"(libs.junit5.platform.launcher)
}
val h2ForJava8: Configuration = configurations.create("h2ForJava8") {
    isCanBeConsumed = false
}
dependencies {
    h2ForJava8(libs.h2forjava8)
}
val probesTestJdks = providers.gradleProperty("airgap.testJdks").orElse("8,11,17,21,25")
    .map { list -> list.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
probesTestJdks.get().forEach { jdk ->
    val task = tasks.register<Test>("probesOnJdk$jdk") {
        group = "verification"
        description = "Runs the H2 fact probes on JDK $jdk."
        testClassesDirs = probes.output.classesDirs
        classpath = if (jdk == "8") probes.runtimeClasspath.filter { !it.name.startsWith("h2-") } + h2ForJava8
            else probes.runtimeClasspath
        useJUnitPlatform()
        val jdkHome = providers.gradleProperty("airgap.jdk$jdk")
        if (jdkHome.isPresent) {
            executable = File(jdkHome.get(), "bin/java").absolutePath
        } else {
            javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(jdk) }
        }
        testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    }
    tasks.check {
        dependsOn(task)
    }
}
