import io.github.fiftieshousewife.airgap.build.runWithOwnAgent
import io.github.fiftieshousewife.airgap.build.withoutRestrictedCallWarnings

plugins {
    `java-library`
    id("io.github.fiftieshousewife.java-conventions")
    alias(libs.plugins.shadow)
    id("io.github.fiftieshousewife.airgap-publishing")
}

// The airgap agent runs inside the projects it guards, on JDK 8 and later: Java 8 bytecode, and nothing in its jar but
// Byte Buddy, relocated under the agent's own package so it never meets the copy Mockito brings.
group = "io.github.fiftieshousewife.airgap"
base.archivesName = "airgap-agent"


underTest {
    // The agent logs nothing and names no logging library to its users.
    logging = false
    // The hooks reach package-private parts of the agent, so they share one package.
    maxClassesPerPackage = 40
    minMutationScore = libs.versions.min.mutation.score.map { it.toInt() }
    // PIT runs in mutationTests, on its own: weekly in CI and before a release.
    mutationTestingInCheck = false
    // The JDK route check's ASM visitors override ASM's own methods, whose signatures take more than three
    // parameters; that one file is kept out of the code-quality checks.
    codeStyleExcludes.add("**/routes/ClassFileVisitors.java")
    // A Struts 1 DispatchAction's methods take the four parameters Struts calls them with; the test's one is kept out too.
    codeStyleExcludes.add("**/routes/OrdersDispatch.java")
}

dependencies {
    implementation(libs.byte.buddy)
    // The dialect rules, carried inside the agent's jar, since they run where its JDBC hook does.
    implementation(project(":airgap-h2:rules"))
    // Only the shared module's text package goes into the agent's jar: what removes credentials from a report line.
    implementation(project(":airgap-agent-api"))
    compileOnly(libs.spotbugs.annotations)
    testCompileOnly(libs.spotbugs.annotations)
    // Every line the agent writes is checked against schema/airgap-report.schema.json.
    testImplementation(libs.json.schema.validator)
    testImplementation(libs.jackson3.yaml)
    // Spring's RestTemplate, whose requests ParsedAnswersTest notes the answer types of.
    testImplementation(libs.spring.web)
    // Spring MVC's DispatcherServlet, started on Spring's mock servlet context, whose routes SpringMvcRoutesTest reads.
    testImplementation(libs.spring.webmvc)
    testImplementation(libs.spring.test)
    testImplementation(libs.javax.servlet.api)
    // Struts 2 and Struts 1, started on the same mock servlet context, whose actions StrutsRoutesTest and
    // Struts1RoutesTest read; Struts 2's default configuration names JSP classes.
    testImplementation(libs.struts2.core)
    testImplementation(libs.javax.servlet.jsp.api)
    testImplementation(libs.struts.core)
    testImplementation(libs.struts.extras)
}

val reportSchema = rootProject.layout.projectDirectory.file("schema/airgap-report.schema.json")
val summarySchema = rootProject.layout.projectDirectory.file("schema/airgap-summary.schema.json")
val settingsSchema = rootProject.layout.projectDirectory.file("schema/airgap-settings.schema.json")
val sqlSchema = rootProject.layout.projectDirectory.file("schema/airgap-sql.schema.json")
val routesSchema = rootProject.layout.projectDirectory.file("schema/airgap-routes.schema.json")
val comparisonsSchema = rootProject.layout.projectDirectory.file("schema/airgap-comparisons.schema.json")
val comparisonPlacesSchema = rootProject.layout.projectDirectory.file("schema/airgap-comparison-places.schema.json")
val agentJarFile = tasks.shadowJar.flatMap { it.archiveFile }
tasks.test {
    systemProperty("airgap.schema", reportSchema.asFile.absolutePath)
    systemProperty("airgap.summarySchema", summarySchema.asFile.absolutePath)
    systemProperty("airgap.settingsSchema", settingsSchema.asFile.absolutePath)
    systemProperty("airgap.sqlSchema", sqlSchema.asFile.absolutePath)
    systemProperty("airgap.routesSchema", routesSchema.asFile.absolutePath)
    systemProperty("airgap.comparisonsSchema", comparisonsSchema.asFile.absolutePath)
    systemProperty("airgap.comparisonPlacesSchema", comparisonPlacesSchema.asFile.absolutePath)
    jvmArgumentProviders.add(io.github.fiftieshousewife.airgap.build.FileProperty("airgap.agentJar", agentJarFile))
    filter {
        excludeTestsMatching("*AgentTestReportsMatchSchemaTest")
        excludeTestsMatching("*OsTraceMatchesReportsTest")
    }
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}

tasks.jar {
    archiveClassifier = "plain"
}

tasks.shadowJar {
    archiveClassifier = ""
    relocate("net.bytebuddy", "io.github.fiftieshousewife.airgap.shaded.bytebuddy")
    dependencies {
        include(dependency("net.bytebuddy:byte-buddy"))
        include(project(":airgap-h2:rules"))
        include(project(":airgap-agent-api"))
    }
    exclude("io/github/fiftieshousewife/airgap/agentapi/*.class", "io/github/fiftieshousewife/airgap/agentapi/json/**")
    exclude("module-info.class", "META-INF/versions/*/module-info.class", "META-INF/maven/**", "META-INF/LICENSE*",
        "META-INF/NOTICE*")
    manifest {
        attributes(
            "Premain-Class" to "io.github.fiftieshousewife.airgap.agent.AirgapAgent",
            "Can-Redefine-Classes" to "true",
            "Can-Retransform-Classes" to "true",
            "Implementation-Title" to "airgap-agent",
            "Implementation-Version" to project.version,
        )
    }
}

tasks.assemble {
    dependsOn(tasks.shadowJar)
}

// The agent jar, for other projects in this build (the JUnit part's tests) to attach.
val agentJarElements: Configuration = configurations.create("agentJarElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts {
    add(agentJarElements.name, tasks.shadowJar)
}

// ---------- The agent's own tests: every hook, with the agent attached, on every supported JDK ----------
// Compiled for Java 8 and run on JUnit 5, so the same tests run on JDK 8 and on every JDK since.
val agentTest: SourceSet = sourceSets.create("agentTest")

tasks.named<JavaCompile>(agentTest.compileJavaTaskName) {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}

dependencies {
    // The agent's classes, to compile against; at run time they come from the agent jar, on the bootstrap class path.
    "agentTestCompileOnly"(sourceSets.main.get().output)
    "agentTestCompileOnly"(libs.spotbugs.annotations)
    "agentTestImplementation"(platform(libs.junit5.bom))
    "agentTestImplementation"(libs.junit5.jupiter.api)
    "agentTestImplementation"(libs.junit5.jupiter.params)
    "agentTestImplementation"(libs.assertj.core)
    // JUnit 4, run by itself in JUnit4NamingTest, to prove the hook in its RunNotifier names each test.
    "agentTestImplementation"(libs.junit4)
    // Spring Boot, started in SpringTest, to prove the Spring hooks name each call's setting and profiles.
    "agentTestImplementation"(libs.spring.boot)
    // Spring MVC's DispatcherServlet, an embedded Tomcat, Struts 2 and Struts 1, which RegisteredRoutesTest starts in
    // a test bench run under the agent; Tomcat 9 holds the servlet API.
    "agentTestImplementation"(libs.spring.webmvc)
    "agentTestImplementation"(libs.spring.test)
    // Spring Security's DaoAuthenticationProvider, whose password check AnyPasswordTest proves skipped with passwords=any.
    "agentTestImplementation"(libs.spring.security.core)
    "agentTestImplementation"(libs.tomcat.embed.core)
    "agentTestImplementation"(libs.struts2.core)
    "agentTestImplementation"(libs.struts.core)
    "agentTestImplementation"(libs.javax.servlet.jsp.api)
    "agentTestRuntimeOnly"("org.junit.jupiter:junit-jupiter-engine")
    "agentTestRuntimeOnly"(libs.junit5.platform.launcher)
    // The common clients old code reaches the network with, each proved refused and reported on every JDK.
    "agentTestImplementation"(libs.apache.httpclient4)
    "agentTestImplementation"(libs.apache.httpclient5)
    "agentTestImplementation"(libs.okhttp)
    "agentTestImplementation"(libs.netty.transport)
    "agentTestRuntimeOnly"(libs.postgresql)
    "agentTestRuntimeOnly"(libs.h2)
    "agentTestRuntimeOnly"(libs.mysql.connector)
    // Oracle's, Microsoft's and jTDS's drivers, each entry point of which JdbcEntryPointsTest asks whether the
    // test bench's redirect reaches; the Java 8 builds, so the same jars run on every JDK.
    "agentTestRuntimeOnly"(libs.ojdbc8)
    "agentTestRuntimeOnly"(libs.mssql.jdbc)
    "agentTestRuntimeOnly"(libs.jtds)
    // Mockito's inline mock maker, the other agent most tests carry, in the same JVM. Its Byte Buddy is the current
    // one, as a project's own build would resolve it, so it reads every supported JDK's classes.
    "agentTestImplementation"(libs.mockito4.core)
    "agentTestImplementation"(libs.mockito4.inline)
    "agentTestImplementation"(libs.byte.buddy)
    "agentTestImplementation"(libs.byte.buddy.agent)
}

// Which JDKs the agent's tests run on: all supported by default, JDK 25 with -Pquick; -Pairgap.testJdks=25 runs one. Each JDK comes from
// Gradle's toolchains, or from -Pairgap.jdk<version>=<JDK home> where a machine keeps its JDKs somewhere else.
val testJdks = providers.gradleProperty("airgap.testJdks")
    .orElse(providers.gradleProperty("quick").map { "25" }).orElse("8,11,17,21,25")
    .map { list -> list.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
val agentJar = tasks.shadowJar.flatMap { it.archiveFile }
// A settings file, as a project would have in testing/airgap.yaml, so the tests prove the agent reads one.
val agentTestSettings = layout.projectDirectory.file("src/agentTest/airgap.yaml")

// H2 2.2 and later need Java 11, so on JDK 8 the tests that send SQL to H2 have its last line for Java 8 instead.
val h2ForJava8: Configuration = configurations.create("h2ForJava8") {
    isCanBeConsumed = false
}
dependencies {
    h2ForJava8(libs.h2forjava8)
}
val withJava8H2 = agentTest.runtimeClasspath.filter { !it.name.startsWith("h2-") } + h2ForJava8

testJdks.get().forEach { jdk ->
    val reportFile = layout.buildDirectory.file("airgap-tests/jdk$jdk/calls.jsonl")
    val task = tasks.register<Test>("agentTestOnJdk$jdk") {
        group = "verification"
        description = "Runs the agent's tests on JDK $jdk, with the agent attached."
        testClassesDirs = agentTest.output.classesDirs
        classpath = if (jdk == "8") withJava8H2 else agentTest.runtimeClasspath
        useJUnitPlatform()
        filter { excludeTestsMatching("*OtherAgentsTest") }
        val jdkHome = providers.gradleProperty("airgap.jdk$jdk")
        if (jdkHome.isPresent) {
            executable = File(jdkHome.get(), "bin/java").absolutePath
        } else {
            javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(jdk) }
        }
        inputs.file(agentTestSettings).withPropertyName("airgapSettings").withPathSensitivity(PathSensitivity.NONE)
        // Files git doesn't track and the tests' JVM didn't write, as a local credentials file is, made afresh by each
        // run, outside the JVM: one in the project, which FileReadRoutesTest reads every way there is, each refused,
        // and writes over; and one outside it, where writes are refused too.
        val untracked = layout.projectDirectory.dir("src/agentTest/untracked")
        val outside = rootProject.layout.projectDirectory.dir(".airgap-test-outside").file("jdk$jdk.properties").asFile
        val fixtures = listOf("jdk$jdk.properties", "jdk$jdk-written-over.properties")
            .map { untracked.file(it).asFile } + outside
        doFirst {
            fixtures.forEach {
                it.parentFile.mkdirs()
                it.writeText("password=from-a-file-git-doesnt-track\n")
            }
        }
        systemProperty("airgap.test.untracked", fixtures[0].absolutePath)
        systemProperty("airgap.test.untrackedToWriteOver", fixtures[1].absolutePath)
        systemProperty("airgap.test.untrackedOutside", outside.absolutePath)
        withoutRestrictedCallWarnings(jdk.toInt())
        runWithOwnAgent(files(agentJar), reportFile, "settings=${agentTestSettings.asFile.absolutePath};"
            + "allow=allowed.example.invalid:8443,lookup-once.example.invalid,process:java,native:airgapallowed,"
            + "tibrv:7522")
        // Under strace the JDK is a wrapper Gradle can't tell from the real one, so the tests would be skipped as up to
        // date, or taken from the build cache, and leave nothing traced: with airgap.osTrace they always run.
        if (providers.gradleProperty("airgap.osTrace").isPresent) {
            outputs.upToDateWhen { false }
            outputs.doNotCacheIf("the tests must run under strace") { true }
        }
    }
    // The other agents tests carry, in a JVM that allows nothing, as a project's does: a test JVM that allowed starting
    // java hid that Mockito's inline mock maker starts java to attach itself, unless the JVM lets it attach from inside.
    val otherAgents = tasks.register<Test>("otherAgentsOnJdk$jdk") {
        group = "verification"
        description = "Runs JaCoCo and Mockito's inline mock maker on JDK $jdk, with the agent allowing nothing."
        testClassesDirs = agentTest.output.classesDirs
        classpath = agentTest.runtimeClasspath
        useJUnitPlatform()
        filter { includeTestsMatching("*OtherAgentsTest") }
        val jdkHome = providers.gradleProperty("airgap.jdk$jdk")
        if (jdkHome.isPresent) {
            executable = File(jdkHome.get(), "bin/java").absolutePath
        } else {
            javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(jdk) }
        }
        withoutRestrictedCallWarnings(jdk.toInt())
        runWithOwnAgent(files(agentJar), layout.buildDirectory.file("airgap-other-agents/jdk$jdk/calls.jsonl"), "")
    }
    tasks.check {
        dependsOn(task, otherAgents)
    }
}

// The JDK's own routes: on every JDK, its classes are read, and every public method that can reach a risky call without
// passing a hook must be on a reviewed list. Run without the agent: the hooks are read from Hook, as the self-check does.
val jdkRoutes: SourceSet = sourceSets.create("jdkRoutes")
tasks.named<JavaCompile>(jdkRoutes.compileJavaTaskName) {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}
dependencies {
    "jdkRoutesImplementation"(sourceSets.main.get().output)
    "jdkRoutesImplementation"(libs.byte.buddy)
    "jdkRoutesImplementation"(platform(libs.junit5.bom))
    "jdkRoutesImplementation"(libs.junit5.jupiter.api)
    "jdkRoutesImplementation"(libs.assertj.core)
    "jdkRoutesCompileOnly"(libs.spotbugs.annotations)
    "jdkRoutesRuntimeOnly"("org.junit.jupiter:junit-jupiter-engine")
    "jdkRoutesRuntimeOnly"(libs.junit5.platform.launcher)
}
testJdks.get().forEach { jdk ->
    val task = tasks.register<Test>("jdkRoutesOnJdk$jdk") {
        group = "verification"
        description = "Checks every public route in JDK $jdk to a risky call passes a hook, or is reviewed."
        testClassesDirs = jdkRoutes.output.classesDirs
        classpath = jdkRoutes.runtimeClasspath
        useJUnitPlatform()
        maxHeapSize = "2g"
        val jdkHome = providers.gradleProperty("airgap.jdk$jdk")
        if (jdkHome.isPresent) {
            executable = File(jdkHome.get(), "bin/java").absolutePath
        } else {
            javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(jdk) }
        }
        systemProperty("airgap.routes.out", layout.buildDirectory.file("jdk-routes/jdk$jdk.tsv").get().asFile.absolutePath)
        // A failure names each unreviewed route in its message: show it whole, so CI's log says which.
        testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    }
    tasks.check {
        dependsOn(task)
    }
}

// PIT under the agent, on every JDK PIT runs on (11 and later): PIT runs a small sample's tests once for each bug it
// plants, in JVMs it starts with its own agent and, here, the airgap agent too, as a project would set PIT's jvmArgs.
// Every planted bug must be caught, and the sample's own refused call must be refused and reported in those JVMs.
val pitUnderAgent: SourceSet = sourceSets.create("pitUnderAgent")
tasks.named<JavaCompile>(pitUnderAgent.compileJavaTaskName) {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}
// PIT itself: the conventions plugin's own pitestTool configuration, with the same command line and JUnit 5 plugin.
val pitestTool: Configuration = configurations.getByName("pitestTool")
dependencies {
    "pitUnderAgentCompileOnly"(libs.spotbugs.annotations)
    "pitUnderAgentImplementation"(platform(libs.junit5.bom))
    "pitUnderAgentImplementation"(libs.junit5.jupiter.api)
    "pitUnderAgentRuntimeOnly"("org.junit.jupiter:junit-jupiter-engine")
    "pitUnderAgentRuntimeOnly"(libs.junit5.platform.launcher)
}
// Mutation testing, kept out of check: PIT on the agent's own code, held to min-mutation-score, and PIT run under the
// agent on every JDK from 11.
val mutationTests = tasks.register("mutationTests") {
    group = "verification"
    description = "Runs PIT on the agent's code, and PIT under the agent on each JDK from 11."
    dependsOn(tasks.named("pitest"))
}
testJdks.get().filter { it.toInt() >= 11 }.forEach { jdk ->
    val out = layout.buildDirectory.dir("pit-under-agent/jdk$jdk")
    val minions = layout.buildDirectory.file("pit-under-agent/jdk$jdk/minions-calls.jsonl")
    val task = tasks.register<JavaExec>("pitestUnderAgentOnJdk$jdk") {
        group = "verification"
        description = "Runs PIT on JDK $jdk with the airgap agent in every JVM it starts."
        classpath = pitestTool + pitUnderAgent.runtimeClasspath
        mainClass = "org.pitest.mutationtest.commandline.MutationCoverageReport"
        val jdkHome = providers.gradleProperty("airgap.jdk$jdk")
        if (jdkHome.isPresent) {
            executable(File(jdkHome.get(), "bin/java").absolutePath)
        } else {
            javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(jdk) }
        }
        // PIT's own JVM starts its test JVMs with java, so that one program is allowed.
        runWithOwnAgent(files(agentJar), layout.buildDirectory.file("pit-under-agent/jdk$jdk/calls.jsonl"),
            "allow=process:java")
        val reportDir = out.get().asFile
        val minionReport = minions.get().asFile
        val sources = file("src/pitUnderAgent/java")
        val jarFile = agentJar
        argumentProviders.add(CommandLineArgumentProvider {
            val jar = jarFile.get().asFile.absolutePath
            listOf(
                "--reportDir", reportDir.absolutePath, "--sourceDirs", sources.absolutePath,
                "--targetClasses", "example.pitsample.Discount", "--targetTests", "example.pitsample.*",
                "--outputFormats", "XML", "--timestampedReports=false", "--mutationThreshold", "100",
                "--jvmArgs", "-Xbootclasspath/a:$jar,-javaagent:$jar=report=${minionReport.absolutePath}",
            )
        })
        inputs.files(pitUnderAgent.output).withPropertyName("sample")
        outputs.dir(out).withPropertyName("pitReports")
        doFirst { minionReport.delete() }
        doLast {
            val mutations = File(reportDir, "mutations.xml").readText()
            check(mutations.contains("status='KILLED'")) { "PIT under the agent killed no mutants" }
            val lines = minionReport.readLines()
            check(lines.any { it.contains("\"target\":\"192.0.2.51:80\"") && it.contains("\"outcome\":\"refused\"") }) {
                "The agent didn't refuse and report the sample's call in PIT's test JVMs"
            }
        }
    }
    mutationTests.configure { dependsOn(task) }
}

// Every line the agent wrote during its own tests, on every JDK, must match the report's schema.
val checkAgentTestReports = tasks.register<Test>("checkAgentTestReports") {
    group = "verification"
    description = "Checks every report line the agent wrote during its own tests against the report's schema."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform()
    filter { includeTestsMatching("*AgentTestReportsMatchSchemaTest") }
    systemProperty("airgap.schema", reportSchema.asFile.absolutePath)
    systemProperty("airgap.summarySchema", summarySchema.asFile.absolutePath)
    systemProperty("airgap.agentTestReports", layout.buildDirectory.dir("airgap-tests").get().asFile.absolutePath)
    dependsOn(tasks.withType<Test>().matching { it.name.startsWith("agentTestOnJdk") })
}
tasks.check {
    dependsOn(checkAgentTestReports)
}

// What the operating system saw the agent's tests do must match what the agent reported: any connection or packet to
// another machine, program started or library opened that the agent didn't report as allowed is a way round it. CI
// runs the agent's tests under strace (maintainer-tools/os-trace/wrap-jdks.sh) and then this, with
// -Pairgap.osTrace=<the folder of traces>.
val osTrace = providers.gradleProperty("airgap.osTrace").map { rootProject.file(it) }
tasks.register<Test>("checkOsTrace") {
    group = "verification"
    description = "Checks the strace records of the agent's own tests against the agent's reports (with airgap.osTrace)."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform()
    filter { includeTestsMatching("*OsTraceMatchesReportsTest") }
    // CI shows only the log: print what the operating system saw that the agent didn't report, in full.
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showCauses = true
    }
    systemProperty("airgap.osTrace", osTrace.map { it.absolutePath }.getOrElse(""))
    systemProperty("airgap.agentTestReports", layout.buildDirectory.dir("airgap-tests").get().asFile.absolutePath)
    dependsOn(tasks.withType<Test>().matching { it.name.startsWith("agentTestOnJdk") })
    enabled = osTrace.isPresent
    if (osTrace.isPresent) {
        inputs.dir(osTrace).withPropertyName("osTrace")
    }
    inputs.dir(layout.buildDirectory.dir("airgap-tests")).withPropertyName("agentTestReports").optional()
}

// Coverage is measured by the unit tests, which run the agent's logic directly. The classes that only make sense with
// the agent attached (its entry point, its hooks and its self-check) are proved by the agent's own tests above, on
// every JDK, instead.
val attachedOnly = listOf(
    "**/agent/AirgapAgent*", "**/agent/start/**", "**/agent/advice/**",
    "**/agent/*/advice/**", "**/agent/Gate*", "**/agent/system/NativeGate*",
    "**/agent/network/SctpGate*", "**/agent/HandOver*", "**/agent/files/FileGate*",
    "**/agent/network/NetworkGate*", "**/agent/files/SecureStreamGate*", "**/agent/probes/**",
    "**/agent/SpringGate*", "**/agent/SpringEnvironments*", "**/agent/SpringSettings*", "**/agent/spring/**",
    "**/agent/tibco/RendezvousGate*", "**/agent/jdbc/JdbcRedirects*", "**/agent/jdbc/SqlRecord*",
    "**/agent/jdbc/SqlResults*", "**/agent/jdbc/StandInListener*", "**/agent/jdbc/StandInServers*",
)
listOf(tasks.jacocoTestReport, tasks.jacocoTestCoverageVerification).forEach { task ->
    task.configure {
        classDirectories.setFrom(files(classDirectories.files.map { fileTree(it) { exclude(attachedOnly) } }))
    }
}

// Mutation testing: PIT plants bugs in the code that decides, refuses and reports each call, and the unit tests must
// catch nearly all of them. The classes that only run with the agent attached are left out, as for coverage.
tasks.named<JavaExec>("pitest") {
    val excludedClasses = listOf(
        "AirgapAgent*", "start.*", "advice.*", "*.advice.*", "Gate*",
        "system.NativeGate*", "network.SctpGate*", "HandOver*", "files.FileGate*", "SpringGate*",
        "SpringEnvironments*", "SpringSettings*", "spring.*", "network.NetworkGate*", "files.SecureStreamGate*",
        "probes.*", "tibco.RendezvousGate*", "jdbc.JdbcRedirects*", "jdbc.SqlRecord*", "jdbc.SqlResults*",
        "jdbc.StandInListener*", "jdbc.StandInServers*",
    ).joinToString(",") { "io.github.fiftieshousewife.airgap.agent.$it" }
    val schemas = listOf(reportSchema, summarySchema, settingsSchema, sqlSchema, routesSchema)
        .map { it.asFile.absolutePath }
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "--excludedClasses", excludedClasses,
            "--excludedTestClasses", "*AgentTestReportsMatchSchemaTest,*OsTraceMatchesReportsTest,*AgentJarTest",
            "--jvmArgs", "-Dairgap.schema=${schemas[0]},-Dairgap.summarySchema=${schemas[1]}," +
                "-Dairgap.settingsSchema=${schemas[2]},-Dairgap.sqlSchema=${schemas[3]}," +
                "-Dairgap.routesSchema=${schemas[4]}",
        )
    })
}

// Byte Buddy is inside the agent's jar, under the agent's own package, so no build tool lists it as a dependency:
// the bill of materials is the one place a security review finds it, and must name it.
val checkBillOfMaterials = tasks.register("checkBillOfMaterials") {
    val billOfMaterials = tasks.named<org.cyclonedx.gradle.CyclonedxDirectTask>("cyclonedxDirectBom")
        .flatMap { it.jsonOutput }
    inputs.file(billOfMaterials)
    doLast {
        if (!billOfMaterials.get().asFile.readText().contains("pkg:maven/net.bytebuddy/byte-buddy@")) {
            throw GradleException("The agent's bill of materials doesn't list Byte Buddy, which its jar holds")
        }
    }
}
tasks.check {
    dependsOn(checkBillOfMaterials)
}

publishing {
    publications {
        create<MavenPublication>("agent") {
            artifactId = "airgap-agent"
            artifact(tasks.shadowJar)
            artifact(tasks.named("sourcesJar"))
            artifact(tasks.named("javadocJar"))
            pom {
                name = "airgap-agent"
                description = "A Java agent that refuses risky calls (network, host lookups, processes) inside the JVM, " +
                    "as an unplugged machine would, and reports each one with the code that made it."
            }
        }
    }
}
