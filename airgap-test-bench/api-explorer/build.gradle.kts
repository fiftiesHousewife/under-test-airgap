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
    api(project(":airgap-test-bench:constraints"))
    implementation(project(":airgap-h2:rules"))
    implementation(project(":airgap-mail-stand-in"))
    implementation(libs.brics.automaton)
    compileOnly(libs.spotbugs.annotations)
    testCompileOnly(libs.spotbugs.annotations)
    testImplementation(project(":airgap-test-bench:constraints", "fixtureClasses"))
    testImplementation(testFixtures(project(":airgap-mail-stand-in")))
    testImplementation(testFixtures(project(":airgap-test-bench:base")))
    testImplementation(libs.gson)
    testImplementation(libs.h2)
    testImplementation(libs.jakarta.persistence.api)
    testImplementation(libs.jakarta.validation.api)
    testImplementation(libs.jakarta.ws.rs.api)
}
