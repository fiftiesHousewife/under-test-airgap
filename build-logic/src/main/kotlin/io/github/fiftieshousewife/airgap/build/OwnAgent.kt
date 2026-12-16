package io.github.fiftieshousewife.airgap.build

import org.gradle.api.Task
import org.gradle.api.file.FileCollection
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
import org.gradle.process.CommandLineArgumentProvider
import org.gradle.process.JavaForkOptions

/**
 * Starts a task's JVM with the airgap agent this build makes, as the Gradle plugin would: the jar on the bootstrap
 * class path and named as the agent, its report cleared when the task starts, and the report and its summary kept as
 * the task's outputs. The tests also get the report's path and the jar's, as the system properties
 * `airgap.test.report` and `airgap.test.agent`.
 *
 * @param agent the agent's jar
 * @param report where the agent writes its report
 * @param settings the agent's settings besides the report, such as `run=test` or `allow=...`
 */
fun <T> T.runWithOwnAgent(agent: FileCollection, report: Provider<RegularFile>, settings: String)
        where T : Task, T : JavaForkOptions {
    inputs.files(agent).withPropertyName("airgapAgent")
    // Outputs, so a task taken from the build cache brings its report and summary back for the checks that read them.
    outputs.file(report).withPropertyName("airgapReport")
    outputs.file(report.map { it.asFile.resolveSibling(it.asFile.name.removeSuffix(".jsonl") + "-summary.json") })
        .withPropertyName("airgapSummary")
    doFirst { report.get().asFile.delete() }
    jvmArgumentProviders.add(OwnAgentArguments(agent, report, settings))
}

private class OwnAgentArguments(
    private val agent: FileCollection,
    private val report: Provider<RegularFile>,
    private val settings: String,
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> {
        val jar = agent.singleFile.absolutePath
        val file = report.get().asFile.absolutePath
        return listOf(
            "-Xbootclasspath/a:$jar",
            // Class data sharing covers only the boot loader's classes once the bootstrap class path grows, and the
            // JVM says so on each start: off, the tests' output holds what they print.
            "-Xshare:off",
            "-javaagent:$jar=report=$file;$settings",
            // As the plugin does for test JVMs: Mockito's inline mock maker attaches from inside, starting no program.
            "-Djdk.attach.allowAttachSelf=true",
            "-Dairgap.test.report=$file",
            "-Dairgap.test.agent=$jar",
        )
    }
}

/**
 * Lets a test JVM on JDK [jdk] make the calls the agent's tests make on purpose without the JDK's warnings about them:
 * a native library loaded (from JDK 22) and Byte Buddy's use of `sun.misc.Unsafe` (from JDK 23), so a warning in the
 * tests' output is one to read. An older JDK knows neither option and is given neither.
 */
fun JavaForkOptions.withoutRestrictedCallWarnings(jdk: Int) {
    if (jdk >= 22) {
        jvmArgs("--enable-native-access=ALL-UNNAMED")
    }
    if (jdk >= 23) {
        jvmArgs("--sun-misc-unsafe-memory-access=allow")
    }
}
