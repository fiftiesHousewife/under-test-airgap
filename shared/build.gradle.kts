import java.nio.file.Files

plugins {
    `java-library`
    id("io.github.fiftieshousewife.java-conventions")
}

// What the build tools' plugins and the local-start loop share: reading and writing JSON, the baseline file, the
// agent's command line, where a project's settings file is, and the names of the report's files. No library of its
// own, and Java 8 bytecode, since each plugin builds these classes into its own jar, to run inside old projects' builds;
// it isn't published on its own.
group = "io.github.fiftieshousewife.airgap"

underTest {
    // Logs nothing: the plugin around it reports.
    logging = false
}

dependencies {
    compileOnly(libs.spotbugs.annotations)
    testCompileOnly(libs.spotbugs.annotations)
}

tasks.named<JavaCompile>("compileJava") {
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
}

// The skills this repo ships to its users, those .apm/skills/ links to, copied into the jar with a list of their files,
// since a jar's folders can't be listed. Each plugin writes them into a project on each run (see ShippedSkills).
val shippedSkills = tasks.register("shippedSkills") {
    val links = rootProject.file(".apm/skills")
    val skills = links.listFiles()!!.filter { Files.isSymbolicLink(it.toPath()) }
        .map { it.name }.sorted()
    val sources = skills.map { rootProject.file(".github/skills/$it") }
    val folder = layout.buildDirectory.dir("generated/shipped-skills")
    inputs.files(sources)
    inputs.property("skills", skills)
    val version = project.version.toString()
    inputs.property("version", version)
    outputs.dir(folder)
    doLast {
        val into = folder.get().asFile.resolve("io/github/fiftieshousewife/airgap/shared/skills")
        into.deleteRecursively()
        val listed = mutableListOf<String>()
        sources.forEach { skill ->
            skill.walkTopDown().filter { it.isFile }.sortedBy { it.path }.forEach { file ->
                val path = skill.name + "/" + file.relativeTo(skill).invariantSeparatorsPath
                into.resolve(path).apply { parentFile.mkdirs() }.writeBytes(file.readBytes())
                listed.add(path)
            }
        }
        into.resolve("files.txt").writeText(listed.joinToString("\n", postfix = "\n"))
        into.resolve("version.txt").writeText(version + "\n")
    }
}
tasks.processResources { from(shippedSkills) }
