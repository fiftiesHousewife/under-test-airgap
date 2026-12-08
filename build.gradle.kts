// Plugins every project shares are declared once here, so all projects load them with the same class loader.
plugins {
    alias(libs.plugins.shadow) apply false
    id("io.github.fiftieshousewife.java-conventions") apply false
    id("io.github.fiftieshousewife.airgap-publishing") apply false
}

// nmcp comes onto the class path with build-logic, so it's applied by id here, without a version.
apply(plugin = "com.gradleup.nmcp.aggregation")

// Maven Central: every published part goes up as one deployment through the Central Portal, published once it passes
// the portal's checks. Needs centralPortalUsername and centralPortalPassword (a Central Portal user token).
configure<nmcp.NmcpAggregationExtension> {
    centralPortal {
        username = providers.gradleProperty("centralPortalUsername")
        password = providers.gradleProperty("centralPortalPassword")
        publishingType = "AUTOMATIC"
    }
}

dependencies {
    listOf(":agent", ":junit", ":stand-ins", ":maven-extension", ":maven-plugin", ":gradle-plugin")
        .forEach { "nmcpAggregation"(project(it)) }
}

// Lombok reaches javac's internals through sun.misc.Unsafe, which a JDK from 24 on warns about on every compile. From
// 23 on the JVM can be told the access is expected, but only as it starts, so javac runs in a process of its own, told
// so when its JDK knows the option. The JDK is read only when javac starts, after each project has chosen it.
class LombokOnNewJdks(@get:Input val version: Provider<Int>) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> =
        if (version.get() >= 23) listOf("--sun-misc-unsafe-memory-access=allow") else emptyList()
}

// ./gradlew check -Pquick: the check to run while working, in a few minutes. It leaves out the examples, the dialect
// contracts, the integration tests and the test classes tagged slow, and runs the agent's and the dialects' tests on JDK 25 only (see
// airgap.testJdks). The full check runs before a push, and in CI.
val quick = providers.gradleProperty("quick").isPresent
// -Psandbox: in an AI assistant's sandbox, leave out the test classes tagged no-sandbox, which serve on this machine's
// own addresses, something the sandbox's network settings stop. A bare ./gradlew, outside the sandbox, runs them.
val sandbox = providers.gradleProperty("sandbox").isPresent
val slowTests = mapOf("examples" to setOf("test"), "dialect-contracts" to setOf("test"))

subprojects {
    if (quick) {
        tasks.matching { it.name == "integrationTest" || it.name in slowTests[project.name].orEmpty() }
            .configureEach { enabled = false }
        // A test class tagged slow starts a whole application or build: end to end, it runs in the full check
        tasks.withType<Test>().configureEach { useJUnitPlatform { excludeTags("slow") } }
    }
    if (sandbox) {
        tasks.withType<Test>().configureEach { useJUnitPlatform { excludeTags("no-sandbox") } }
    }
    tasks.withType<JavaCompile>().configureEach {
        options.isFork = true
        options.forkOptions.jvmArgumentProviders.add(
                LombokOnNewJdks(javaCompiler.map { it.metadata.languageVersion.asInt() }))
    }
    // The advice PMD gives (a stream rather than a for-each loop) is in each project's advice report; printed too, it
    // buries the build's own output.
    tasks.withType<Pmd>().matching { it.name == "pmdAdvice" }.configureEach {
        isConsoleOutput = false
    }
}
