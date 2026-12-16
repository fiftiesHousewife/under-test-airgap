package io.github.fiftieshousewife.airgap.build

import org.gradle.api.Project
import org.gradle.testing.jacoco.tasks.JacocoReportBase

/**
 * Leaves the classes matching [patterns] out of the unit tests' coverage report and its check: code only another
 * suite can run, such as the classes that start a real Postgres, which the integration tests prove and the quick check
 * and a sandbox can't run.
 */
fun Project.leaveOutOfCoverage(vararg patterns: String) {
    listOf("jacocoTestReport", "jacocoTestCoverageVerification").forEach { name ->
        tasks.named(name, JacocoReportBase::class.java) {
            classDirectories.setFrom(files(classDirectories.files.map { fileTree(it) { exclude(*patterns) } }))
        }
    }
}
