import io.github.fiftieshousewife.airgap.build.leaveOutOfCoverage
import io.github.fiftieshousewife.airgap.build.postgresPlatform
import java.security.MessageDigest

plugins {
    `java-library`
    `java-test-fixtures`
    id("io.github.fiftieshousewife.java-conventions")
}

group = "io.github.fiftieshousewife.airgap"

underTest {
    logging = false
}

leaveOutOfCoverage("**/databases/PostgresProcess*", "**/databases/PostgresServer*", "**/databases/PostgresSystems*",
    "**/databases/FreshRequests*")

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}

dependencies {
    api(project(":airgap-test-bench:schema-inference"))
    implementation(project(":airgap-mail-stand-in"))
    compileOnly(libs.spotbugs.annotations)
    compileOnly(libs.zonky.embedded.postgres)
    testCompileOnly(libs.spotbugs.annotations)
    testFixturesCompileOnly(libs.spotbugs.annotations)
    testFixturesImplementation(platform(libs.junit5.bom))
    testFixturesImplementation(libs.junit5.platform.launcher)
    testImplementation(testFixtures(project(":airgap-mail-stand-in")))
    testImplementation(libs.junit5.platform.launcher)
    testImplementation(libs.zonky.embedded.postgres) { exclude(group = "io.zonky.test.postgres") }
    testImplementation("io.zonky.test.postgres:embedded-postgres-binaries-${postgresPlatform()}:" +
            libs.versions.postgres.binaries.get())
}

val postgresJars: Configuration = configurations.create("postgresJars") {
    isCanBeConsumed = false
}
dependencies {
    postgresJars(libs.zonky.embedded.postgres) { exclude(group = "io.zonky.test.postgres") }
    listOf("darwin-amd64", "darwin-arm64v8", "linux-amd64", "linux-arm64v8", "windows-amd64").forEach {
        postgresJars("io.zonky.test.postgres:embedded-postgres-binaries-$it:" + libs.versions.postgres.binaries.get())
    }
    postgresJars("org.slf4j:slf4j-simple:" + libs.versions.zonky.slf4j.get())
    postgresJars(libs.h2)
}

val postgresChecksums = tasks.register("postgresChecksums") {
    val jars: FileCollection = postgresJars
    val folder = layout.buildDirectory.dir("generated/postgres-checksums")
    inputs.files(jars)
    outputs.dir(folder)
    doLast {
        val file = folder.get()
                .file("io/github/fiftieshousewife/airgap/testbench/databases/airgap-postgres-sha256.properties").asFile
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
    from(postgresChecksums)
}
