plugins {
    id("diwan.java-library")
    `java-test-fixtures`
}

description = "Diwan Contracts: shared interfaces and the error-code base for the Diwan libraries."

dependencies {
    // The contract tests of the interfaces use the published kits of the testing project.
    testImplementation(project(":testing"))

    // The fixtures assert with JUnit; the BOM version matches build-logic's diwan.java-library.
    testFixturesImplementation(platform("org.junit:junit-bom:6.1.3"))
    testFixturesImplementation("org.junit.jupiter:junit-jupiter")
}

// The test fixtures serve the kit tests only: their variants stay out of the published component.
val javaComponent = components["java"] as AdhocComponentWithVariants
javaComponent.withVariantsFromConfiguration(configurations["testFixturesApiElements"]) { skip() }
javaComponent.withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) { skip() }
// The publishing plugin adds the fixtures' sources variant late, so skip it after evaluation.
afterEvaluate {
    javaComponent.withVariantsFromConfiguration(configurations["testFixturesSourcesElements"]) {
        skip()
    }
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
val aboutDirs = listOf(
    "src/main/java", "src/test/java", "src/testFixtures/java",
    "testing/src/main/java", "testing/src/test/java", "scripts",
)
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

// Shipped-codes check: the pin file may only grow after the last release tag. The check run is tolerant of a
// missing tag; shippedCodesRelease adds --require-tag. It reads git history, so it is never up to date.
val shippedPin = "src/test/resources/org/aristonis/diwan/contracts/error/shipped-codes.txt"
val shippedSelfTestMarker = layout.buildDirectory.file("shipped-codes/self-test-ok").get().asFile

tasks.register<Exec>("shippedCodes") {
    group = "verification"
    description = "Checks the shipped-codes pin file against the last release tag."
    workingDir = aboutRoot
    outputs.upToDateWhen { false }
    commandLine(aboutJava, "scripts/ShippedCodes.java", shippedPin)
}

tasks.register<Exec>("shippedCodesRelease") {
    group = "verification"
    description = "Release check: the shipped-codes pin file against the last release tag, which must exist."
    workingDir = aboutRoot
    outputs.upToDateWhen { false }
    commandLine(aboutJava, "scripts/ShippedCodes.java", "--require-tag", shippedPin)
}

tasks.register<Exec>("shippedCodesSelfTest") {
    group = "verification"
    description = "Runs the shipped-codes checker against its fixtures."
    workingDir = aboutRoot
    inputs.file(File(aboutRoot, "scripts/ShippedCodes.java"))
    inputs.dir(File(aboutRoot, "scripts/shipped-fixtures"))
    outputs.file(shippedSelfTestMarker)
    commandLine(aboutJava, "scripts/ShippedCodes.java", "--stamp", shippedSelfTestMarker.absolutePath,
        "--expect", "scripts/shipped-fixtures")
}

tasks.check {
    dependsOn("aboutHeaders", "aboutHeadersSelfTest", "shippedCodes", "shippedCodesSelfTest", ":testing:check")
}
