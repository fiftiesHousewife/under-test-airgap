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
    api(project(":airgap-test-bench:api-explorer"))
    implementation(project(":airgap-mail-stand-in"))
    implementation(libs.javapoet)
    compileOnly(libs.spotbugs.annotations)
    testCompileOnly(libs.spotbugs.annotations)
    testImplementation(testFixtures(project(":airgap-test-bench:base")))
    testImplementation(testFixtures(project(":airgap-mail-stand-in")))
    testImplementation(libs.restassured)
    testImplementation(libs.junit5.platform.launcher)
    testImplementation(libs.hamcrest)
    testImplementation(libs.jackson2.databind)
}

tasks.processResources {
    val testDependencies = mapOf("airgap" to project.version.toString(), "h2" to libs.versions.h2.get(),
            "restassuredGroovy5" to libs.versions.restassured.groovy5.get(),
            "restassuredGroovy4" to libs.versions.restassured.groovy4.get(), "junit" to libs.versions.junit5.get(),
            "liquibase" to libs.versions.liquibase.get())
    inputs.properties(testDependencies)
    filesMatching("**/airgap-test-dependencies.properties") { expand(testDependencies) }
}

val springBootVersions: Map<String, FileCollection> = mapOf("2" to libs.spring.boot, "4" to libs.spring.boot4)
        .mapValues { (version, library) ->
            configurations.create("springBoot${version}Jars") { isCanBeConsumed = false }.also {
                dependencies.add(it.name, library)
            }
        }

tasks.withType<Test>().configureEach {
    springBootVersions.forEach { (version, jars) ->
        inputs.files(jars)
        jvmArgumentProviders.add(CommandLineArgumentProvider {
            listOf("-Dairgap.springBoot$version=" + jars.files.joinToString(File.pathSeparator))
        })
    }
}

val generatedSamplesFolder = layout.buildDirectory.dir("generated/samples")
val generatedSamples: SourceSet = sourceSets.create("generatedSamples")
val writeGeneratedSamples = tasks.register<JavaExec>("writeGeneratedSamples") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "io.github.fiftieshousewife.airgap.testbench.fortesting.GeneratedSamples"
    val behaviours = rootProject.files("example-applications/petclinic/testing/airgap-behaviours.json",
            "example-applications/oracle-hr/testing/airgap-behaviours.json")
    inputs.files(behaviours)
    outputs.dir(generatedSamplesFolder)
    val written = generatedSamplesFolder.get().asFile
    args(written.absolutePath, rootDir.absolutePath)
    doFirst { written.deleteRecursively() }
}
listOf("cpdCheck", "cpdAdvice", "testOnlyCodeAdvice", "checkPackageSize").forEach { name ->
    tasks.matching { it.name == name }.configureEach { dependsOn(writeGeneratedSamples) }
}
generatedSamples.java.srcDir(files(generatedSamplesFolder.map { it.dir("java") }).builtBy(writeGeneratedSamples))
generatedSamples.resources.srcDir(files(generatedSamplesFolder.map { it.dir("resources") })
        .builtBy(writeGeneratedSamples))
dependencies {
    "generatedSamplesImplementation"(libs.spring.boot)
    "generatedSamplesImplementation"(libs.restassured)
    "generatedSamplesImplementation"(platform(libs.junit5.bom))
    "generatedSamplesImplementation"(libs.junit5.jupiter.api)
    "generatedSamplesImplementation"(libs.liquibase.core)
    "generatedSamplesImplementation"(project(":airgap-h2"))
    "generatedSamplesImplementation"(project(":airgap-mail-stand-in"))
}

