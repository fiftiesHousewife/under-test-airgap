plugins {
    `java-library`
    id("io.github.fiftieshousewife.java-conventions")
    id("io.github.fiftieshousewife.airgap-publishing")
}

// A Maven plugin with one goal, test-bench: the test bench, around the application a Maven module builds. A
// core extension can't run a loop around a goal, so this is a plugin of its own (see docs/decisions/0031-the-gradle-
// plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md). Java 8
// bytecode, compiled against the oldest Maven API supported; its descriptor is written by hand, in
// src/main/resources/META-INF/maven/plugin.xml, so no Maven build is needed to build it.
group = "io.github.fiftieshousewife.airgap"
base.archivesName = "airgap-maven-plugin"

underTest {
    // Logs through Maven's own log, which every goal is given.
    logging = false
}

// The loop's classes travel inside the plugin's own jar.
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

dependencies {
    // The goal's test applications read a service's answer with each client the loop reads: RestTemplate, RestClient
    // and WebClient, with Jackson or Gson, and Feign, with Gson or Jackson 3.
    testImplementation(libs.spring6.web)
    testImplementation(libs.spring6.webflux)
    testImplementation(libs.jackson2.databind)
    testImplementation(libs.gson)
    testImplementation(libs.feign.core)
    testImplementation(libs.feign.gson)
    testImplementation(libs.feign.jackson3)
    testImplementation(libs.jackson3.databind)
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
    // Maven provides its own API to every plugin.
    compileOnly(libs.maven.core)
    compileOnly(libs.spotbugs.annotations)
    // The agent each start runs with, as an ordinary dependency, so a security review sees it.
    runtimeOnly(project(mapOf("path" to ":airgap-agent", "configuration" to "agentJarElements")))
    testImplementation(libs.maven.core)
    testCompileOnly(libs.spotbugs.annotations)
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("META-INF/maven/plugin.xml") {
        filter { line -> line.replace("@airgap.version@", version) }
    }
}

publishing {
    publications {
        create<MavenPublication>("mavenPlugin") {
            artifactId = "airgap-maven-plugin"
            from(components["java"])
            pom {
                packaging = "maven-plugin"
                name = "airgap-maven-plugin"
                description = "A Maven plugin whose test-bench goal makes an application start on its own under the " +
                    "airgap agent, standing in for each system a start reaches."
            }
        }
    }
}
