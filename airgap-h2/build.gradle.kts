
plugins {
    `java-library`
    id("io.github.fiftieshousewife.java-conventions")
    id("io.github.fiftieshousewife.airgap-publishing")
    alias(libs.plugins.shadow)
}

group = "io.github.fiftieshousewife.airgap"
base.archivesName = "airgap-h2"

underTest {
    logging = false
}

dependencies {
    implementation(project(":airgap-h2:rules"))
    shadow(libs.h2)
    compileOnly(libs.spotbugs.annotations)
    testImplementation(libs.h2)
    testCompileOnly(libs.spotbugs.annotations)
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
    dependencies {
        include(project(":airgap-h2:rules"))
    }
    exclude("META-INF/maven/**")
}

tasks.assemble {
    dependsOn(tasks.shadowJar)
}

publishing {
    publications {
        create<MavenPublication>("h2") {
            artifactId = "airgap-h2"
            from(components["shadow"])
            artifact(tasks.named("sourcesJar"))
            artifact(tasks.named("javadocJar"))
            pom {
                name = "airgap-h2"
                description = "H2 that behaves like Oracle, SQL Server, Sybase, MySQL or Postgres: a JDBC driver " +
                    "that opens H2 in a database's dialect, with the airgap agent's dialect rules, from a " +
                    "jdbc:airgap: URL."
            }
        }
    }
}
