plugins {
    `java-library`
    id("io.github.fiftieshousewife.java-conventions")
}

// The dialect rules: what lets an application written for one database run on H2 standing in for it, under the
// local-start loop. Each dialect's rules are data (a pack of SQL run on each new stand-in database, statement
// rewrites, and statements skipped), and the engine applies them to each statement before H2 sees it. No library of
// its own, Java 8 bytecode, and no java.sql types: the agent carries it, on the bootstrap class path, where JDBC is
// reached through the application's own class loader. Each rule has a contract case in src/test/resources/cases/,
// run against H2 in the dialect's mode.
group = "io.github.fiftieshousewife.airgap"

underTest {
    logging = false
    // PIT runs in mutationTests, which the full check runs, as the agent's does; CI runs it as a step of its own. The skips, the
    // deferred statements and the back-references decide what reaches H2, so are held as the agent's deciding code is.
    minMutationScore = libs.versions.min.mutation.score.map { it.toInt() }
    mutationTestingInCheck = false
}

dependencies {
    compileOnly(libs.spotbugs.annotations)
    testImplementation(libs.h2)
    testImplementation(libs.ojdbc8)
    testImplementation(libs.mssql.jdbc)
    testImplementation(libs.jtds)
    testImplementation(libs.postgresql)
    testImplementation(libs.spring.jdbc)
    testImplementation(libs.mybatis)
    testCompileOnly(libs.spotbugs.annotations)
}

// The classes that keep, load and revert the stand-in's data for local start and the generated tests are left out of
// PIT: they decide nothing that reaches H2, and their tests are the stand-ins module's, through airgap's driver, which
// PIT here doesn't run. Line coverage, from both modules' tests, still holds them.
tasks.named<JavaExec>("pitest") {
    val excludedClasses = listOf("data.*", "jdbc.TableData*", "jdbc.TestData*", "jdbc.OwnWork*", "jdbc.StartedCopies*")
        .joinToString(",") { "io.github.fiftieshousewife.airgap.dialects.$it" }
    argumentProviders.add(CommandLineArgumentProvider { listOf("--excludedClasses", excludedClasses) })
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
val probesTestJdks = providers.gradleProperty("airgap.testJdks")
    .orElse(providers.gradleProperty("quick").map { "25" }).orElse("8,11,17,21,25")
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

// The bootstrap alias probe: the two classes in bootstrapFunctions go on the bootstrap class path, where the dialects
// module and its pack functions are, and H2 must make a function of the one naming only java.base types, and refuse
// the one any of whose methods names java.sql. On JDK 11, the first where the bootstrap loader can't see java.sql.
val bootstrapFunctions: SourceSet = sourceSets.create("bootstrapFunctions")
tasks.named<JavaCompile>(bootstrapFunctions.compileJavaTaskName) {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}
val bootstrapAliasProbe = tasks.register<JavaExec>("bootstrapAliasProbe") {
    group = "verification"
    description = "Checks H2 makes functions of java.base-only classes on the bootstrap class path, and no others."
    classpath = probes.runtimeClasspath
    mainClass = "io.github.fiftieshousewife.airgap.dialects.probes.BootstrapAliasProbe"
    val functions = bootstrapFunctions.output.classesDirs
    inputs.files(functions)
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOf("-Xbootclasspath/a:" + functions.files.joinToString(File.pathSeparator))
    })
    val jdkHome = providers.gradleProperty("airgap.jdk11")
    if (jdkHome.isPresent) {
        setExecutable(File(jdkHome.get(), "bin/java").absolutePath)
    } else {
        javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(11) }
    }
}
tasks.check {
    dependsOn(bootstrapAliasProbe)
}
