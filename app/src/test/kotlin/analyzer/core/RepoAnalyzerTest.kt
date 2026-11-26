package analyzer.core

import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RepoAnalyzerTest {

    /** Каталог из четырёх файлов из условия задания. */
    private fun createSample(root: File) {
        root.write("src/A.kt", "package sample\nclass A")
        root.write("src/B.kt", "package sample\nclass B\n")
        root.write("README.md", "")
        root.write("notes.txt", "ignored")
    }

    @Test
    fun `extension report for the four-file sample`() = withTempDir { root ->
        createSample(root)
        assertEquals(
            listOf(ExtensionStats("kt", 2, 4), ExtensionStats("md", 1, 0)),
            RepoAnalyzer.analyze(root).byExtension,
        )
    }

    @Test
    fun `longest files report for the four-file sample`() = withTempDir { root ->
        createSample(root)
        assertEquals(
            listOf("src/A.kt" to 2, "src/B.kt" to 2, "README.md" to 0),
            RepoAnalyzer.analyze(root).longestFiles.map { it.path to it.lines },
        )
    }

    @Test
    fun `empty directory gives two empty reports`() = withTempDir { root ->
        assertEquals(AnalysisReport(emptyList(), emptyList()), RepoAnalyzer.analyze(root))
    }

    @Test
    fun `missing path and regular file are rejected`() = withTempDir { root ->
        assertFailsWith<IllegalArgumentException> { RepoAnalyzer.analyze(File(root, "missing")) }
        val file = root.write("file.kt", "x")
        assertFailsWith<IllegalArgumentException> { RepoAnalyzer.analyze(file) }
    }

    @Test
    fun `line counting edge cases`() = withTempDir { root ->
        assertEquals(0, RepoAnalyzer.countLines(root.write("empty.kt", "")))
        assertEquals(1, RepoAnalyzer.countLines(root.write("one.kt", "abc")))
        assertEquals(1, RepoAnalyzer.countLines(root.write("one-nl.kt", "abc\n")))
        assertEquals(3, RepoAnalyzer.countLines(root.write("blank-inside.kt", "a\n\nb\n")))
        assertEquals(2, RepoAnalyzer.countLines(root.write("crlf.kt", "a\r\nb\r\n")))
    }

    @Test
    fun `service directories are skipped at any depth, similar names are not`() = withTempDir { root ->
        root.write(".git/hooks/x.kt", "a")
        root.write(".gradle/y.kts", "a")
        root.write("build/z.kt", "a")
        root.write("module/build/generated.md", "a")
        root.write("builder/kept.kt", "a\nb")
        root.write("module/src/build.gradle.kts", "a")
        assertEquals(
            listOf("builder/kept.kt", "module/src/build.gradle.kts"),
            RepoAnalyzer.scan(root).map { it.path }.sorted(),
        )
    }

    @Test
    fun `only kt, kts and md are counted`() = withTempDir { root ->
        root.write("a.kt", "1")
        root.write("b.kts", "1\n2")
        root.write("c.md", "1\n2\n3")
        root.write("d.java", "1")
        root.write("e.KT", "1")
        root.write("noext", "1")
        assertEquals(
            listOf(ExtensionStats("kt", 1, 1), ExtensionStats("kts", 1, 2), ExtensionStats("md", 1, 3)),
            RepoAnalyzer.analyze(root).byExtension,
        )
    }

    @Test
    fun `top three by lines, ties by path`() = withTempDir { root ->
        root.write("z.kt", "1\n2\n3")
        root.write("b.kt", "1\n2")
        root.write("a.kt", "1\n2")
        root.write("c.kt", "1\n2")
        root.write("d.md", "1")
        assertEquals(
            listOf("z.kt" to 3, "a.kt" to 2, "b.kt" to 2),
            RepoAnalyzer.analyze(root).longestFiles.map { it.path to it.lines },
        )
    }

    @Test
    fun `fewer than three files are all shown`() = withTempDir { root ->
        root.write("only.kt", "1")
        assertEquals(listOf("only.kt"), RepoAnalyzer.analyze(root).longestFiles.map { it.path })
    }

    @Test
    fun `symbolic links to files and directories are skipped`() = withTempDir { root ->
        val outside = createTempDirectory("repo-analyzer-outside").toFile()
        try {
            outside.write("linked/inside.kt", "1\n2\n3")
            val target = outside.write("target.kt", "1")
            root.write("real.kt", "1")
            val linksCreated = try {
                Files.createSymbolicLink(File(root, "dir-link").toPath(), File(outside, "linked").toPath())
                Files.createSymbolicLink(File(root, "file-link.kt").toPath(), target.toPath())
                true
            } catch (_: IOException) {
                false
            } catch (_: UnsupportedOperationException) {
                false
            }
            assumeTrue(linksCreated, "symbolic links are not available on this system")
            assertEquals(listOf("real.kt"), RepoAnalyzer.scan(root).map { it.path })
        } finally {
            outside.deleteRecursively()
        }
    }
}

internal fun File.write(relativePath: String, content: String): File {
    val file = File(this, relativePath)
    file.parentFile.mkdirs()
    file.writeText(content)
    return file
}

internal fun withTempDir(block: (File) -> Unit) {
    val dir = createTempDirectory("repo-analyzer-test").toFile()
    try {
        block(dir)
    } finally {
        dir.deleteRecursively()
    }
}
