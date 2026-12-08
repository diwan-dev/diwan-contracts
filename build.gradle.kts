plugins {
    id("diwan.java-library")
}

description = "Diwan Contracts: shared interfaces and the error-code base for the Diwan libraries."

// Code-size report: lists main Java files over 500 code lines. It only reports; it never fails the build and
// is not wired into check. The action keeps its values local, so the configuration cache can store the task.
tasks.register("codeSize") {
    group = "verification"
    description = "Lists main Java files over 500 code lines."
    val projectDirectory = layout.projectDirectory.asFile
    doLast {
        val limit = 500
        val blockComment = Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL)
        val oversized = File(projectDirectory, "src/main/java")
            .walkTopDown()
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
