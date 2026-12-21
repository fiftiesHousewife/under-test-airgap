plugins {
    id("io.github.fiftieshousewife.java-conventions")
    `java-gradle-plugin`
    alias(libs.plugins.plugin.publish)
    id("io.github.fiftieshousewife.airgap-publishing")
}

// The Gradle wiring: a plugin that starts every Test and JavaExec task (and so bootRun) with the agent. It runs inside
// old projects' builds, so it's Java 8 bytecode compiled against the oldest Gradle API it supports (see
// docs/decisions/0010-the-gradle-wiring-supports-gradle-5-6-and-later-proved-on-each-major-version.md), and the
// integration tests run a sample build on the latest release of each supported major version.
group = "io.github.fiftieshousewife.airgap"
base.archivesName = "airgap-gradle-plugin"

underTest {
    // Names no logging library to the builds that apply it: Gradle provides its own.
    logging = false
    adviceExcludes.add("**/AgentArguments.java")
}

// java-gradle-plugin adds the API of the Gradle running this build; the plugin is compiled against the oldest it
// supports instead, so a newer API can't slip in.
listOf("api", "compileOnlyApi", "compileOnly", "implementation").forEach { name ->
    configurations.findByName(name)?.dependencies?.removeIf { it is FileCollectionDependency }
}

gradlePlugin {
    website = "https://github.com/fiftiesHousewife/under-test-airgap"
    vcsUrl = "https://github.com/fiftiesHousewife/under-test-airgap.git"
    plugins {
        create("airgap") {
            id = "io.github.fiftieshousewife.airgap"
            implementationClass = "io.github.fiftieshousewife.airgap.gradle.AirgapPlugin"
            displayName = "airgap"
            description = "Starts every test run and application start (including Spring Boot's bootRun) with the " +
                "airgap agent, which refuses and reports calls to other machines, and gives the tests its JUnit listener."
            tags = listOf("testing", "security", "network", "java-agent", "legacy-code")
        }
    }
}

// The test bench's classes, and those it shares with the Maven plugins, travel inside the plugin's own jar, so the plugin still brings no dependency into the
// builds that apply it.
val bundled: Configuration = configurations.create("bundled") {
    isCanBeConsumed = false
    isTransitive = false
}
configurations.named("compileOnly") { extendsFrom(bundled) }
configurations.named("testImplementation") { extendsFrom(bundled) }
tasks.named<Jar>("jar") {
    dependsOn(bundled)
    from(provider { bundled.map { zipTree(it) } })
    exclude("module-info.class")
}
tasks.named<PluginUnderTestMetadata>("pluginUnderTestMetadata") {
    pluginClasspath.from(bundled)
}

dependencies {
    bundled(project(":airgap-agent-api"))
    bundled(project(":airgap-test-bench:base"))
    bundled(project(":airgap-test-bench:api-document"))
    bundled(project(":airgap-test-bench:schema-inference"))
    bundled(project(":airgap-test-bench:stand-in-servers"))
    bundled(project(":airgap-test-bench:constraints"))
    bundled(project(":airgap-test-bench:api-explorer"))
    bundled(project(":airgap-test-bench:generated-tests"))
    bundled(project(":airgap-test-bench:loop"))
    bundled(project(":airgap-h2:rules"))
    bundled(project(":airgap-h2"))
    bundled(project(":airgap-mail-stand-in"))
    bundled(libs.javapoet)
    bundled(libs.asm.analysis)
    bundled(libs.asm.tree)
    bundled(libs.asm)
    bundled(libs.brics.automaton)
    compileOnly(libs.gradle.api.oldest.supported)
    compileOnly(libs.spotbugs.annotations)
    testCompileOnly(libs.spotbugs.annotations)
    testImplementation(gradleApi())
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}

// Gradle's ProjectBuilder defines classes in java.lang's class loader, which JDK 17 and later allow only when opened.
tasks.test {
    jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("**/airgap-plugin.properties") { expand("version" to version) }
}

// ---------- Integration tests: a sample build under the plugin, on each supported Gradle ----------
val integrationTest: SourceSet = sourceSets.getByName("integrationTest")
val sampleTestLibraries: Configuration = configurations.create("sampleTestLibraries") {
    isCanBeConsumed = false
}
// JUnit 5, which runs on Java 8, for the sample that proves the try-it script names tests on the JUnit Platform.
val sampleJupiterLibraries: Configuration = configurations.create("sampleJupiterLibraries") {
    isCanBeConsumed = false
}
dependencies {
    "integrationTestImplementation"(gradleTestKit())
    "integrationTestCompileOnly"(libs.spotbugs.annotations)
    "integrationTestImplementation"(platform(libs.junit.bom))
    "integrationTestImplementation"(libs.junit.jupiter)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestRuntimeOnly"(libs.junit.platform.launcher)
    // The sample build's tests use JUnit 4, handed to it as files so it needs no package repository but the local one.
    sampleTestLibraries(libs.junit4)
    sampleJupiterLibraries(platform(libs.junit5.bom))
    sampleJupiterLibraries("org.junit.jupiter:junit-jupiter")
    sampleJupiterLibraries(libs.junit5.platform.launcher)
}

// Each Gradle runs on a JDK it supports; the newest is the Gradle running this build.
val gradleOnJdk = libs.versions.gradle.tested.get().split(",").zip(listOf("8", "11", "17", "21"))
fun jdkHome(jdk: String): Provider<String> {
    val given = providers.gradleProperty("airgap.jdk$jdk")
    // A compiler, not only a launcher: the sample build compiles code, and a Java runtime without a compiler would
    // be found as a launcher.
    return if (given.isPresent) given else javaToolchains.compilerFor { languageVersion = JavaLanguageVersion.of(jdk) }
        .map { it.metadata.installationPath.asFile.absolutePath }
}
val integrationRepo = rootProject.layout.buildDirectory.dir("integration-repo")

val integrationTestTask = tasks.named<Test>("integrationTest") {
    group = "verification"
    description = "Runs a sample build under the plugin on the latest release of each supported major Gradle version."
    testClassesDirs = integrationTest.output.classesDirs
    classpath = integrationTest.runtimeClasspath
    useJUnitPlatform()
    dependsOn(":airgap-agent:publishAllPublicationsToIntegrationRepository",
        ":airgap-junit:publishAllPublicationsToIntegrationRepository", "publishAllPublicationsToIntegrationRepository")
    inputs.files(sampleTestLibraries, sampleJupiterLibraries)
    // The jars the sample builds use, so a change to the agent or the JUnit part runs these tests again.
    inputs.files(fileTree(integrationRepo) { include("**/*.jar") }).withPropertyName("publishedJars")
    val homes = gradleOnJdk.map { (gradle, jdk) -> jdkHome(jdk).map { "$gradle=$it" } }
    val currentJdk = jdkHome("25")
    val repo = integrationRepo
    val libraries = files(sampleTestLibraries)
    val jupiter = files(sampleJupiterLibraries)
    val version = project.version.toString()
    val distributions = providers.gradleProperty("airgap.gradleDistributions")
    val initScript = rootProject.file("tools/try-it/airgap.init.gradle")
    inputs.file(initScript).withPropertyName("initScript")
    val testKit = providers.gradleProperty("airgap.testKit").orNull
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOfNotNull(
            testKit?.let { "-Dairgap.testKit=$it" },
            "-Dairgap.it.gradleVersions=${homes.joinToString(",") { it.get() }}",
            "-Dairgap.it.currentJdk=${currentJdk.get()}",
            "-Dairgap.it.repo=${repo.get().asFile.absolutePath}",
            "-Dairgap.it.version=$version",
            "-Dairgap.it.junit=${libraries.files.joinToString(File.pathSeparator) { it.absolutePath }}",
            "-Dairgap.it.jupiter=${jupiter.files.joinToString(File.pathSeparator) { it.absolutePath }}",
            "-Dairgap.it.initScript=${initScript.absolutePath}",
            distributions.orNull?.let { "-Dairgap.it.distributions=$it" },
        )
    })
}
tasks.check {
    dependsOn(integrationTestTask)
}

// java-gradle-plugin's own publications: the plugin's jar, and the marker Gradle looks for when a build asks for the
// plugin by id. Both go to Maven Central; the Gradle Plugin Portal gets the plugin from publishPlugins.
publishing.publications.withType<MavenPublication>().configureEach {
    if (name == "pluginMaven") {
        artifactId = "airgap-gradle-plugin"
        pom {
            name = "airgap-gradle-plugin"
            description = "Starts every Gradle test run and application start with the airgap agent."
        }
    } else {
        pom {
            name = "airgap-gradle-plugin marker"
            description = "Points the plugin id io.github.fiftieshousewife.airgap at airgap-gradle-plugin."
        }
    }
}
