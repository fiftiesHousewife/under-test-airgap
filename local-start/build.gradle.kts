import java.security.MessageDigest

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
    api(project(":shared"))
    // Rows the explorer makes with SQL are written with the dialects' Sql, which quotes every name and value.
    implementation(project(":dialects"))
    implementation(project(":stand-ins"))
    testImplementation(testFixtures(project(":stand-ins")))
    testImplementation("io.rest-assured:rest-assured:" + libs.versions.restassured.groovy4.get())
    testImplementation(libs.junit5.platform.launcher)
    implementation(libs.javapoet)
    implementation(libs.asm.analysis)
    compileOnly(libs.spotbugs.annotations)
    // The stand-in answers' generator runs on the application's class path, with the application's own Jackson.
    compileOnly(libs.jackson2.databind)
    compileOnly(libs.gson)
    compileOnly(libs.jackson3.databind)
    // The Postgres stand-in runs on Zonky's embedded Postgres, which each plugin fetches only when a system uses it.
    compileOnly(libs.zonky.embedded.postgres)
    testImplementation(libs.jackson2.databind)
    testImplementation(libs.gson)
    testImplementation(libs.hamcrest)
    testImplementation(libs.jackson3.databind)
    testImplementation(libs.jackson2.jsr310)
    testImplementation(libs.jackson2.jdk8)
    // The explorer's catalog reader is tested on an H2 database, as the stand-in serves one.
    testImplementation(libs.h2)
    testCompileOnly(libs.spotbugs.annotations)
    testImplementation(libs.jakarta.persistence.api)
    testImplementation(libs.jakarta.validation.api)
    testImplementation(libs.jakarta.ws.rs.api)
    // The inferred schema's changelog is run by Liquibase itself in a test, on a real Postgres.
    testImplementation(libs.liquibase.core)
    // The Postgres stand-in's test starts a real one, with the binaries for the machine the build runs on.
    testImplementation(libs.zonky.embedded.postgres) { exclude(group = "io.zonky.test.postgres") }
    testImplementation("io.zonky.test.postgres:embedded-postgres-binaries-${postgresPlatform()}:" +
            libs.versions.postgres.binaries.get())
}

// Zonky's name for this machine, as PostgresLibraries works it out for the loop.
fun postgresPlatform(): String {
    val os = System.getProperty("os.name").lowercase()
    val arch = System.getProperty("os.arch").lowercase()
    val system = if (os.contains("mac")) "darwin" else if (os.contains("win")) "windows" else "linux"
    return system + "-" + if (arch.contains("aarch64") || arch.contains("arm64")) "arm64v8" else "amd64"
}

// Every jar the Postgres stand-in can fetch, on every platform Zonky has binaries for: what each plugin's build tool
// fetches when a system needs it, as PostgresLibraries names it.
val postgresJars: Configuration = configurations.create("postgresJars") {
    isCanBeConsumed = false
}
dependencies {
    postgresJars(libs.zonky.embedded.postgres) { exclude(group = "io.zonky.test.postgres") }
    listOf("darwin-amd64", "darwin-arm64v8", "linux-amd64", "linux-arm64v8", "windows-amd64").forEach {
        postgresJars("io.zonky.test.postgres:embedded-postgres-binaries-$it:" + libs.versions.postgres.binaries.get())
    }
    postgresJars("org.slf4j:slf4j-simple:" + libs.versions.zonky.slf4j.get())
    // H2, which the dialect stand-ins put on the application's class path where it has none.
    postgresJars(libs.h2)
}

// The SHA-256 of each of those jars, by file name, which the loop checks each fetched jar against before running it.
val postgresChecksums = tasks.register("postgresChecksums") {
    val jars: FileCollection = postgresJars
    val folder = layout.buildDirectory.dir("generated/postgres-checksums")
    inputs.files(jars)
    outputs.dir(folder)
    doLast {
        val file = folder.get()
                .file("io/github/fiftieshousewife/airgap/localstart/databases/airgap-postgres-sha256.properties").asFile
        file.parentFile.mkdirs()
        file.writeText(jars.files.sortedBy { it.name }.joinToString("") { jar ->
            val digest = MessageDigest.getInstance("SHA-256").digest(jar.readBytes())
            jar.name + "=" + digest.joinToString("") { "%02x".format(it) } + "\n"
        })
    }
}

tasks.processResources {
    val versions = mapOf("zonky" to libs.versions.zonky.embedded.postgres.get(),
            "postgres" to libs.versions.postgres.binaries.get(), "slf4j" to libs.versions.zonky.slf4j.get(),
            "h2" to libs.versions.h2.get())
    inputs.properties(versions)
    filesMatching("**/airgap-postgres.properties") { expand(versions) }
    // The test dependencies local start adds to a project's build file, at the versions this build uses.
    val testDependencies = mapOf("airgap" to project.version.toString(), "h2" to libs.versions.h2.get(),
            "restassuredGroovy5" to libs.versions.restassured.groovy5.get(),
            "restassuredGroovy4" to libs.versions.restassured.groovy4.get(), "junit" to libs.versions.junit5.get(),
            "liquibase" to libs.versions.liquibase.get())
    inputs.properties(testDependencies)
    filesMatching("**/airgap-test-dependencies.properties") { expand(testDependencies) }
    from(postgresChecksums)
}

// Spring Boot's oldest and newest major versions, for the test that starts an application through the class local
// start generates for its tests: each one changed how an application's context can be reached from outside.
val springBootVersions: Map<String, FileCollection> = mapOf("2" to libs.spring.boot, "4" to libs.spring.boot4)
        .mapValues { (version, library) ->
            configurations.create("springBoot${version}Jars") { isCanBeConsumed = false }.also {
                dependencies.add(it.name, library)
            }
        }
tasks.withType<Test>().configureEach {
    val approvedEndpoints = layout.projectDirectory.dir("approved/endpoints")
    inputs.dir(approvedEndpoints).withPathSensitivity(PathSensitivity.RELATIVE).optional()
    systemProperty("airgap.approvedEndpoints", approvedEndpoints.asFile.absolutePath)
    systemProperty("airgap.endpointResults", layout.buildDirectory.dir("endpoints").get().asFile.absolutePath)
    systemProperty("airgap.approveEndpoints", providers.gradleProperty("approveEndpoints").isPresent)
    providers.gradleProperty("airgap.running").orNull?.let { systemProperty("airgap.running", it) }
    providers.gradleProperty("airgap.results").orNull?.let { systemProperty("airgap.results", it) }
    providers.gradleProperty("airgap.endpoints").orNull?.let { systemProperty("airgap.endpoints", it) }
    if (providers.gradleProperty("approveEndpoints").isPresent || providers.gradleProperty("airgap.running").isPresent) {
        outputs.upToDateWhen { false }
    }
    springBootVersions.forEach { (version, jars) ->
        inputs.files(jars)
        jvmArgumentProviders.add(CommandLineArgumentProvider {
            listOf("-Dairgap.springBoot$version=" + jars.files.joinToString(File.pathSeparator))
        })
    }
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}

// What local start generates, for the examples' approved behaviours as one application's, compiled and held to this repo's own checks as
// a source set of its own: the component written for testing, and its tests. Java 8 libraries, since a generated test
// must compile in an old project.
val generatedSamplesFolder = layout.buildDirectory.dir("generated/samples")
val generatedSamples: SourceSet = sourceSets.create("generatedSamples")
val writeGeneratedSamples = tasks.register<JavaExec>("writeGeneratedSamples") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "io.github.fiftieshousewife.airgap.localstart.fortesting.GeneratedSamples"
    val behaviours = rootProject.files("examples/petclinic/testing/airgap-behaviours.json",
            "examples/oracle-hr/testing/airgap-behaviours.json")
    inputs.files(behaviours)
    outputs.dir(generatedSamplesFolder)
    val written = generatedSamplesFolder.get().asFile
    args(written.absolutePath, rootDir.absolutePath)
    doFirst { written.deleteRecursively() }
}
// The checks that read every source folder read the generated samples too, once written
listOf("cpdCheck", "cpdAdvice", "testOnlyCodeAdvice", "checkPackageSize").forEach { name ->
    tasks.matching { it.name == name }.configureEach { dependsOn(writeGeneratedSamples) }
}
generatedSamples.java.srcDir(files(generatedSamplesFolder.map { it.dir("java") }).builtBy(writeGeneratedSamples))
generatedSamples.resources.srcDir(files(generatedSamplesFolder.map { it.dir("resources") })
        .builtBy(writeGeneratedSamples))
dependencies {
    "generatedSamplesImplementation"(libs.spring.boot)
    "generatedSamplesImplementation"("io.rest-assured:rest-assured:" + libs.versions.restassured.groovy4.get())
    "generatedSamplesImplementation"(platform(libs.junit5.bom))
    "generatedSamplesImplementation"(libs.junit5.jupiter.api)
    "generatedSamplesImplementation"(libs.liquibase.core)
    "generatedSamplesImplementation"(project(":stand-ins"))
}
