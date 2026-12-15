plugins {
    `java-library`
    id("io.github.fiftieshousewife.java-conventions")
}

// The dialect rules' contract tests beyond each rule's case, never published. Layer 2 replays real migrations
// (corpora/, and schemas read from Spring Batch's and Quartz's jars) through the dialect rules into H2, and checks what
// happened to each change and each statement against an approved ledger. Layer 3 replays the same into a real
// Postgres's recorded schema, compares what H2 leaves with it, and checks the differences against an approved list.
// Run with -PapproveDialectContracts to approve what a run makes, after reading it, and with -PrecordRealSchemas to
// record each corpus's schema from a real Postgres, which only that needs. compareWithRealDatabases runs each dialect's
// cases on the real database in a container, with Docker, outside check and the agent.
group = "io.github.fiftieshousewife.airgap"

underTest {
    logging = false
}

dependencies {
    implementation(project(":airgap-h2:rules"))
    implementation(libs.liquibase.core)
    implementation(libs.h2)
    implementation(libs.postgresql)
    implementation(libs.zonky.embedded.postgres) { exclude(group = "io.zonky.test.postgres") }
    implementation("io.zonky.test.postgres:embedded-postgres-binaries-${postgresPlatform()}:" +
            libs.versions.postgres.binaries.get())
    compileOnly(libs.spotbugs.annotations)
    testCompileOnly(libs.spotbugs.annotations)
    testRuntimeOnly(libs.spring.batch.core) { isTransitive = false }
    testRuntimeOnly(libs.quartz) { isTransitive = false }
    testImplementation(libs.testcontainers.oracle.free)
    testRuntimeOnly(libs.ojdbc8)
}

// Zonky's name for this machine, as the local-start loop works it out.
fun postgresPlatform(): String {
    val os = System.getProperty("os.name").lowercase()
    val arch = System.getProperty("os.arch").lowercase()
    val system = if (os.contains("mac")) "darwin" else if (os.contains("win")) "windows" else "linux"
    return system + "-" + if (arch.contains("aarch64") || arch.contains("arm64")) "arm64v8" else "amd64"
}

tasks.named<Test>("test") {
    useJUnitPlatform { excludeTags("real-database") }
    val corpora = layout.projectDirectory.dir("corpora")
    val approved = layout.projectDirectory.dir("approved")
    inputs.dir(corpora).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(approved).withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("airgap.corpora", corpora.asFile.absolutePath)
    systemProperty("airgap.approved", approved.asFile.absolutePath)
    systemProperty("airgap.approve", providers.gradleProperty("approveDialectContracts").isPresent)
    systemProperty("airgap.recordRealSchemas", providers.gradleProperty("recordRealSchemas").isPresent)
    systemProperty("user.timezone", "UTC")
    if (providers.gradleProperty("approveDialectContracts").isPresent
            || providers.gradleProperty("recordRealSchemas").isPresent) {
        outputs.upToDateWhen { false }
    }
}

tasks.register<Test>("compareWithRealDatabases") {
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("real-database") }
    systemProperty("airgap.cases", project(":airgap-h2:rules").file("src/test/resources/cases").absolutePath)
    systemProperty("airgap.approved", layout.projectDirectory.dir("approved").asFile.absolutePath)
    systemProperty("airgap.approve", providers.gradleProperty("approveDialectContracts").isPresent)
    systemProperty("airgap.oracleImage", libs.versions.oracle.free.image.get())
    systemProperty("user.timezone", "UTC")
    outputs.upToDateWhen { false }
}
