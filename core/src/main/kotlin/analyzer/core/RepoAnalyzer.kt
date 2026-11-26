package analyzer.core

import java.io.File
import java.nio.file.Files

/** Исходный файл, найденный при обходе: путь относительно корня, расширение и число строк. */
data class SourceFile(val path: String, val extension: String, val lines: Int)

/** Строка первого отчёта: сколько файлов с этим расширением и сколько в них строк. */
data class ExtensionStats(val extension: String, val files: Int, val lines: Int)

/** Результат анализа каталога: оба отчёта. */
data class AnalysisReport(
    val byExtension: List<ExtensionStats>,
    val longestFiles: List<SourceFile>,
)

object RepoAnalyzer {
    val SOURCE_EXTENSIONS: Set<String> = setOf("kt", "kts", "md")
    val SKIPPED_DIRECTORIES: Set<String> = setOf(".git", ".gradle", "build")
    const val LONGEST_LIMIT: Int = 3

    /** Обходит [root] и строит оба отчёта. [root] должен быть существующим каталогом. */
    fun analyze(root: File): AnalysisReport {
        val files = scan(root)
        return AnalysisReport(
            byExtension = countByExtension(files),
            longestFiles = longestFiles(files),
        )
    }

    /**
     * Рекурсивно находит обычные файлы с расширениями из [SOURCE_EXTENSIONS].
     * Каталоги из [SKIPPED_DIRECTORIES] и символические ссылки пропускаются.
     */
    fun scan(root: File): List<SourceFile> {
        require(root.isDirectory) { "Not a directory: $root" }
        return root.walkTopDown()
            .onEnter { dir -> dir == root || (dir.name !in SKIPPED_DIRECTORIES && !isSymlink(dir)) }
            .filter { it.isFile && it.extension in SOURCE_EXTENSIONS && !isSymlink(it) }
            .map { file ->
                SourceFile(
                    path = file.relativeTo(root).invariantSeparatorsPath,
                    extension = file.extension,
                    lines = countLines(file),
                )
            }
            .toList()
    }

    /** Пустой файл — 0 строк; последняя строка без перевода строки тоже считается. */
    fun countLines(file: File): Int = file.useLines { lines -> lines.count() }

    /** Число файлов и строк по каждому расширению, расширения по алфавиту. */
    fun countByExtension(files: List<SourceFile>): List<ExtensionStats> {
        val fileCounts = sortedMapOf<String, Int>()
        val lineCounts = sortedMapOf<String, Int>()
        for (file in files) {
            fileCounts[file.extension] = (fileCounts[file.extension] ?: 0) + 1
            lineCounts[file.extension] = (lineCounts[file.extension] ?: 0) + file.lines
        }
        return fileCounts.map { (extension, count) ->
            ExtensionStats(extension, count, lineCounts.getValue(extension))
        }
    }

    /** Самые длинные файлы: больше строк — выше, при равенстве — по пути по алфавиту. */
    fun longestFiles(files: List<SourceFile>, limit: Int = LONGEST_LIMIT): List<SourceFile> =
        files.sortedWith(compareByDescending<SourceFile> { it.lines }.thenBy { it.path })
            .take(limit)

    private fun isSymlink(file: File): Boolean = Files.isSymbolicLink(file.toPath())
}
