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
    listOf(":agent", ":junit", ":maven-extension", ":maven-plugin", ":gradle-plugin")
        .forEach { "nmcpAggregation"(project(it)) }
}

// Lombok reaches javac's internals through sun.misc.Unsafe, which a JDK from 24 on warns about on every compile. From
// 23 on the JVM can be told the access is expected, but only as it starts, so javac runs in a process of its own, told
// so when its JDK knows the option. The JDK is read only when javac starts, after each project has chosen it.
class LombokOnNewJdks(@get:Input val version: Provider<Int>) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> =
        if (version.get() >= 23) listOf("--sun-misc-unsafe-memory-access=allow") else emptyList()
}

subprojects {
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
    // A deliberate use of a JDK API the check refuses says why, in the module's own SuppressForbidden; AGENTS.md lists
    // each.
    tasks.withType<de.thetaphi.forbiddenapis.gradle.CheckForbiddenApis>().configureEach {
        suppressAnnotations = setOf("**.SuppressForbidden")
    }
}
