package analyzer.cli

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MainTest {

    private class Result(val code: Int, val out: String, val err: String)

    private fun runCli(vararg args: String): Result {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = PrintStream(out, true, Charsets.UTF_8).use { o ->
            PrintStream(err, true, Charsets.UTF_8).use { e -> run(arrayOf(*args), o, e) }
        }
        return Result(code, out.toString(Charsets.UTF_8), err.toString(Charsets.UTF_8))
    }

    private val repoRoot = File(System.getProperty("repo.root") ?: ".")

    private fun tempDir(block: (File) -> Unit) {
        val dir = createTempDirectory("repo-analyzer-cli").toFile()
        try {
            block(dir)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `prints both reports for the four-file sample`() {
        val result = runCli(File(repoRoot, "samples/four-files").path)
        assertEquals(0, result.code)
        assertEquals("", result.err)
        assertEquals(
            """
            Files by extension:
              kt: 2 files, 4 lines
              md: 1 file, 0 lines

            Longest files:
              1. src/A.kt (2)
              2. src/B.kt (2)
              3. README.md (0)

            """.trimIndent(),
            result.out,
        )
    }

    @Test
    fun `empty directory prints empty reports`() = tempDir { dir ->
        val result = runCli(dir.path)
        assertEquals(0, result.code)
        assertEquals("Files by extension:\n  (none)\n\nLongest files:\n  (none)\n", result.out)
    }

    @Test
    fun `missing path exits with non-zero code and a message`() = tempDir { dir ->
        val result = runCli(File(dir, "missing").path)
        assertEquals(EXIT_BAD_PATH, result.code)
        assertEquals("", result.out)
        assertTrue(result.err.startsWith("Error: path does not exist:"), result.err)
    }

    @Test
    fun `path to a file exits with non-zero code and a message`() = tempDir { dir ->
        val file = File(dir, "A.kt").apply { writeText("class A") }
        val result = runCli(file.path)
        assertEquals(EXIT_BAD_PATH, result.code)
        assertEquals("", result.out)
        assertTrue(result.err.startsWith("Error: not a directory:"), result.err)
    }

    @Test
    fun `wrong number of arguments prints usage`() {
        val none = runCli()
        assertEquals(EXIT_USAGE, none.code)
        assertTrue(none.err.startsWith("Usage:"), none.err)
        assertEquals(EXIT_USAGE, runCli("a", "b").code)
    }
}
