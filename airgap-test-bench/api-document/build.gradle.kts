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
}
