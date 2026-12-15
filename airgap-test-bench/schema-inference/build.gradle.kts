import io.github.fiftieshousewife.airgap.build.postgresPlatform

plugins {
    `java-library`
    id("io.github.fiftieshousewife.java-conventions")
}

group = "io.github.fiftieshousewife.airgap"

underTest {
    logging = false
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}

dependencies {
    api(project(":airgap-test-bench:base"))
    compileOnly(libs.spotbugs.annotations)
    testCompileOnly(libs.spotbugs.annotations)
    testImplementation(testFixtures(project(":airgap-test-bench:stand-in-servers")))
    testImplementation(project(":airgap-test-bench:constraints", "fixtureClasses"))
    testImplementation(libs.jakarta.persistence.api)
    testImplementation(libs.liquibase.core)
    testImplementation(libs.zonky.embedded.postgres) { exclude(group = "io.zonky.test.postgres") }
    testImplementation("io.zonky.test.postgres:embedded-postgres-binaries-${postgresPlatform()}:" +
            libs.versions.postgres.binaries.get())
}

tasks.named<Test>("test") {
    mustRunAfter(":airgap-test-bench:stand-in-servers:test", ":airgap-test-bench:stand-in-servers:integrationTest")
}
