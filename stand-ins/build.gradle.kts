import de.thetaphi.forbiddenapis.gradle.CheckForbiddenApis

plugins {
    `java-library`
    id("io.github.fiftieshousewife.java-conventions")
    id("io.github.fiftieshousewife.airgap-publishing")
    alias(libs.plugins.shadow)
}

// What a component written for testing stands in with, as a test dependency: a JDBC driver that opens H2 in a
// database's dialect, with the dialect rules the agent applies under local start. The dialects module is inside the
// jar; H2 is a dependency, so a project needs only this one. Java 8, as the agent is.
group = "io.github.fiftieshousewife.airgap"
base.archivesName = "airgap-stand-ins"

underTest {
    logging = false
}

dependencies {
    implementation(project(":dialects"))
    shadow(libs.h2)
    compileOnly(libs.spotbugs.annotations)
    testImplementation(libs.h2)
    testCompileOnly(libs.spotbugs.annotations)
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}

// java.sql.Driver makes the driver declare getParentLogger, naming java.util.logging's Logger, which it never uses.
// The class carries @SuppressForbidden, but the check here is given no suppress annotations, so the class is left out
// of it until java-conventions passes them.
tasks.named<CheckForbiddenApis>("forbiddenApisMain") {
    exclude("**/AirgapDriver.class")
}

tasks.jar {
    archiveClassifier = "plain"
}

tasks.shadowJar {
    archiveClassifier = ""
    dependencies {
        include(project(":dialects"))
    }
    exclude("META-INF/maven/**")
}

tasks.assemble {
    dependsOn(tasks.shadowJar)
}

publishing {
    publications {
        create<MavenPublication>("standIns") {
            artifactId = "airgap-stand-ins"
            from(components["shadow"])
            artifact(tasks.named("sourcesJar"))
            artifact(tasks.named("javadocJar"))
            pom {
                name = "airgap-stand-ins"
                description = "Stand-ins for a component written for testing: a JDBC driver that opens H2 in a " +
                    "database's dialect, with the airgap agent's dialect rules, from a jdbc:airgap: URL."
            }
        }
    }
}
