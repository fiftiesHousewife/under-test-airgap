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

tasks.withType<Test>().configureEach {
    val approvedEndpoints = layout.projectDirectory
        .dir("src/test/resources/io/github/fiftieshousewife/airgap/testbench/explore/lending/runs/endpoints/approved")
    systemProperty("airgap.approvedEndpoints", approvedEndpoints.asFile.absolutePath)
    systemProperty("airgap.endpointResults", layout.buildDirectory.dir("endpoints").get().asFile.absolutePath)
    systemProperty("airgap.approveEndpoints", providers.gradleProperty("approveEndpoints").isPresent)
    providers.gradleProperty("airgap.running").orNull?.let { systemProperty("airgap.running", it) }
    providers.gradleProperty("airgap.results").orNull?.let { systemProperty("airgap.results", it) }
    providers.gradleProperty("airgap.endpoints").orNull?.let { systemProperty("airgap.endpoints", it) }
    if (providers.gradleProperty("approveEndpoints").isPresent || providers.gradleProperty("airgap.running").isPresent) {
        outputs.upToDateWhen { false }
    }
}
