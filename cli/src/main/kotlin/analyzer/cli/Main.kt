package analyzer.cli

import analyzer.core.AnalysisReport
import analyzer.core.RepoAnalyzer
import java.io.File
import java.io.IOException
import java.io.PrintStream
import java.io.UncheckedIOException
import kotlin.system.exitProcess

const val EXIT_OK: Int = 0
const val EXIT_BAD_PATH: Int = 1
const val EXIT_USAGE: Int = 2

/** Запускает анализ по аргументам командной строки и возвращает код завершения. */
fun run(args: Array<String>, out: PrintStream, err: PrintStream): Int {
    if (args.size != 1) {
        err.println("Usage: repo-analyzer <directory>")
        return EXIT_USAGE
    }
    val path = args[0]
    val root = File(path)
    if (!root.exists()) {
        err.println("Error: path does not exist: $path")
        return EXIT_BAD_PATH
    }
    if (!root.isDirectory) {
        err.println("Error: not a directory: $path")
        return EXIT_BAD_PATH
    }
    val report = try {
        RepoAnalyzer.analyze(root)
    } catch (e: IOException) {
        err.println("Error: cannot read files in $path: ${e.message}")
        return EXIT_BAD_PATH
    } catch (e: UncheckedIOException) {
        err.println("Error: cannot read files in $path: ${e.message}")
        return EXIT_BAD_PATH
    }
    out.print(formatReport(report))
    return EXIT_OK
}

/** Текст обоих отчётов. Строки разделены символом \n. */
fun formatReport(report: AnalysisReport): String = buildString {
    appendLine("Files by extension:")
    if (report.byExtension.isEmpty()) appendLine("  (none)")
    for (stats in report.byExtension) {
        appendLine("  ${stats.extension}: ${plural(stats.files, "file")}, ${plural(stats.lines, "line")}")
    }
    appendLine()
    appendLine("Longest files:")
    if (report.longestFiles.isEmpty()) appendLine("  (none)")
    report.longestFiles.forEachIndexed { index, file ->
        appendLine("  ${index + 1}. ${file.path} (${file.lines})")
    }
}

private fun plural(count: Int, word: String): String = if (count == 1) "$count $word" else "$count ${word}s"

fun main(args: Array<String>) {
    val code = run(args, System.out, System.err)
    if (code != EXIT_OK) exitProcess(code)
}
