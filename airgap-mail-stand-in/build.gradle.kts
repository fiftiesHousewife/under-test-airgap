plugins {
    `java-library`
    `java-test-fixtures`
    id("io.github.fiftieshousewife.java-conventions")
    id("io.github.fiftieshousewife.airgap-publishing")
}

group = "io.github.fiftieshousewife.airgap"
base.archivesName = "airgap-mail-stand-in"

underTest {
    logging = false
}

dependencies {
    compileOnly(libs.spotbugs.annotations)
    testCompileOnly(libs.spotbugs.annotations)
    testFixturesCompileOnly(libs.spotbugs.annotations)
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}

val javaComponent = components["java"] as AdhocComponentWithVariants
listOf("testFixturesApiElements", "testFixturesRuntimeElements").forEach {
    javaComponent.withVariantsFromConfiguration(configurations[it]) { skip() }
}

publishing {
    publications {
        create<MavenPublication>("mailStandIn") {
            artifactId = "airgap-mail-stand-in"
            from(components["java"])
            pom {
                name = "airgap-mail-stand-in"
                description = "A mail server for tests, on this machine: it takes the mail an application sends, " +
                    "over SMTP with TLS, and keeps it for the tests to read, such as the code a login mailed."
            }
        }
    }
}
