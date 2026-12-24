package cat.xlagunas.designsystem

import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isGreaterThan
import java.io.File
import kotlin.test.Test

class ModulePurityTest {
    private val forbidden = Regex("^import (android\\.|java\\.|javax\\.|androidx\\.(?!compose\\.))")

    @Test
    fun givenMainSources_whenScanningImports_thenNoPlatformOnlyImport() {
        val sources = File("src/commonMain").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertThat(sources.size).isGreaterThan(0)

        val violations =
            sources.flatMap { file ->
                file.readLines().filter { forbidden.containsMatchIn(it) }.map { "${file.name}: $it" }
            }

        assertThat(violations).isEmpty()
    }
}
