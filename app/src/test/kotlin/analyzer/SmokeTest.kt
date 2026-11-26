package analyzer

import kotlin.test.Test
import kotlin.test.assertTrue

class SmokeTest {
    @Test
    fun `greeting mentions the project`() {
        assertTrue(greeting().startsWith("repo-analyzer"))
    }
}
