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
    api(project(":airgap-test-bench:generated-tests"))
    implementation(project(":airgap-h2:rules"))
    implementation(project(":airgap-mail-stand-in"))
    compileOnly(libs.spotbugs.annotations)
    compileOnly(libs.jackson2.databind)
    compileOnly(libs.gson)
    compileOnly(libs.jackson3.databind)
    testCompileOnly(libs.spotbugs.annotations)
    testImplementation(testFixtures(project(":airgap-test-bench:base")))
    testImplementation(testFixtures(project(":airgap-test-bench:stand-in-servers")))
    testImplementation(testFixtures(project(":airgap-mail-stand-in")))
    testImplementation(libs.jackson2.databind)
    testImplementation(libs.gson)
    testImplementation(libs.jackson3.databind)
    testImplementation(libs.jackson2.jsr310)
    testImplementation(libs.jackson2.jdk8)
}

tasks.withType<Test>().configureEach {
    providers.gradleProperty("airgap.running").orNull?.let { systemProperty("airgap.running", it) }
}
