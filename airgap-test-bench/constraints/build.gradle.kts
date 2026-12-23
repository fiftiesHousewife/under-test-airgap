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
    api(project(":airgap-test-bench:stand-in-servers"))
    api(project(":airgap-test-bench:api-document"))
    api(libs.asm.analysis)
    implementation(project(":airgap-h2:rules"))
    compileOnly(libs.spotbugs.annotations)
    testCompileOnly(libs.spotbugs.annotations)
    testImplementation(testFixtures(project(":airgap-test-bench:base")))
    testImplementation(libs.jakarta.persistence.api)
    testImplementation(libs.jakarta.validation.api)
    testImplementation(libs.jakarta.ws.rs.api)
    testImplementation(libs.jackson2.databind)
    testImplementation(libs.gson)
    testImplementation(libs.h2)
    testImplementation(libs.json.schema.validator)
}

val fixtureClasses: Configuration = configurations.create("fixtureClasses") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts {
    add(fixtureClasses.name, sourceSets.test.map { it.output.classesDirs.singleFile }) {
        builtBy(tasks.named("testClasses"))
    }
}

tasks.register("pathReadingClasspath") {
    val classpath = sourceSets.main.get().runtimeClasspath
    val written = layout.buildDirectory.file("path-reading-classpath.txt")
    inputs.files(classpath)
    outputs.file(written)
    doLast { written.get().asFile.writeText(classpath.asPath) }
}

tasks.withType<Test>().configureEach {
    providers.gradleProperty("airgap.rulesTrial").orNull?.let { systemProperty("airgap.rulesTrial", it) }
    systemProperty("airgap.approveRules", providers.gradleProperty("approveRules").isPresent)
    if (providers.gradleProperty("airgap.rulesTrial").isPresent) {
        outputs.upToDateWhen { false }
    }
}
