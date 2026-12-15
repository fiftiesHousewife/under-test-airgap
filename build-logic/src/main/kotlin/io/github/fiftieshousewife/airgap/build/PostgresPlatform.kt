package io.github.fiftieshousewife.airgap.build

/**
 * Zonky's name for the machine the build runs on, as the local-start loop's PostgresLibraries works it out: the
 * embedded Postgres binaries a test that starts a real Postgres needs.
 */
fun postgresPlatform(): String {
    val os = System.getProperty("os.name").lowercase()
    val arch = System.getProperty("os.arch").lowercase()
    val system = if (os.contains("mac")) "darwin" else if (os.contains("win")) "windows" else "linux"
    return system + "-" + if (arch.contains("aarch64") || arch.contains("arm64")) "arm64v8" else "amd64"
}
