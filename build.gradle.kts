plugins {
    id("diwan.java-library")
}

description = "Diwan Contracts: shared interfaces and the error-code base for the Diwan libraries."

dependencies {
    // The contract tests of the interfaces use the published kits of the testing project.
    testImplementation(project(":testing"))
}

// The root tests exercise the kits of :testing, so root coverage measures them too. The source set is
// resolved here, at configuration time, so no task reads another project while it runs.
evaluationDependsOn(":testing")
val kitMain = project(":testing").extensions.getByType<SourceSetContainer>()["main"]

tasks.jacocoTestReport {
    classDirectories.from(kitMain.output.classesDirs)
    sourceDirectories.from(kitMain.allJava.srcDirs)
}

tasks.jacocoTestCoverageVerification {
    classDirectories.from(kitMain.output.classesDirs)
    sourceDirectories.from(kitMain.allJava.srcDirs)
}

// Main code of both projects: the library here and the testing project's kits.
val mainSourceDirs = listOf("src/main/java", "testing/src/main/java")

// Code-size report: lists main Java files over 500 code lines. It only reports; it never fails the build and
// is not wired into check. The action keeps its values local, so the configuration cache can store the task.
tasks.register("codeSize") {
    group = "verification"
    description = "Lists main Java files over 500 code lines."
    val projectDirectory = layout.projectDirectory.asFile
    doLast {
        val limit = 500
        val blockComment = Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL)
        val oversized = mainSourceDirs
            .flatMap { File(projectDirectory, it).walkTopDown().toList() }
            .filter { it.isFile && it.extension == "java" }
            .map { file ->
                val codeLines = file.readText().replace(blockComment, "").lines().count { line ->
                    val trimmed = line.trim()
                    trimmed.isNotEmpty() && !trimmed.startsWith("//")
                }
                Pair(codeLines, file.relativeTo(projectDirectory).invariantSeparatorsPath)
            }
            .filter { (count, _) -> count > limit }
            .sortedWith(compareByDescending<Pair<Int, String>> { it.first }.thenBy { it.second })
            .toList()
        if (oversized.isEmpty()) {
            println("No main file over $limit code lines")
        }
        oversized.forEach { (count, path) -> println("$count $path") }
    }
}

// About-header check: every Java file, main, test and the checker itself, must carry its about header
// (rule A18). The checker writes the marker only on success, so a clean tree is up to date on the next run.
val aboutJava = System.getProperty("java.home") + "/bin/java"
val aboutRoot = layout.projectDirectory.asFile
val aboutDirs = listOf("src/main/java", "src/test/java", "testing/src/main/java", "testing/src/test/java", "scripts")
val aboutMarker = layout.buildDirectory.file("about-headers/ok").get().asFile
val aboutSelfTestMarker = layout.buildDirectory.file("about-headers/self-test-ok").get().asFile

tasks.register<Exec>("aboutHeaders") {
    group = "verification"
    description = "Checks the about header of every Java file."
    workingDir = aboutRoot
    aboutDirs.forEach { dir -> inputs.files(fileTree(File(aboutRoot, dir)) { include("**/*.java") }) }
    outputs.file(aboutMarker)
    commandLine(listOf(aboutJava, "scripts/AboutHeaders.java", "--stamp", aboutMarker.absolutePath) +
        aboutDirs.filter { File(aboutRoot, it).isDirectory })
}

tasks.register<Exec>("aboutHeadersSelfTest") {
    group = "verification"
    description = "Runs the about-header checker against its fixtures."
    workingDir = aboutRoot
    inputs.file(File(aboutRoot, "scripts/AboutHeaders.java"))
    inputs.dir(File(aboutRoot, "scripts/about-fixtures"))
    outputs.file(aboutSelfTestMarker)
    commandLine(aboutJava, "scripts/AboutHeaders.java", "--stamp", aboutSelfTestMarker.absolutePath,
        "--expect", "scripts/about-fixtures")
}

tasks.check {
    dependsOn("aboutHeaders", "aboutHeadersSelfTest", ":testing:check")
}
