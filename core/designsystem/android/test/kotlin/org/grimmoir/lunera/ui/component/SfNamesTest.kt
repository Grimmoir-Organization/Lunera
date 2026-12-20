package org.grimmoir.lunera.ui.component

import com.composables.sfsymbols.SfSymbol
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class SfNamesTest {
    @Test
    fun everySfLiteralResolves() {
        val roots = listOf(File("src/main/kotlin")) +
            File("../config/android-sources.txt").readLines()
                .map { File("../$it/android/main/kotlin") }
        assertTrue("Missing Android sources", roots.all { it.isDirectory })
        val re = Regex("""\bsf\("([^"]+)"\)""")
        val bad = roots.asSequence().flatMap { it.walkTopDown() }.filter { it.extension == "kt" }
            .flatMap { f -> re.findAll(f.readText()).map { it.groupValues[1] to f.name } }
            .filter { (n, _) -> SfSymbol.named(n) == null }
            .distinct().toList()
        assertTrue("Unknown SF symbols: $bad", bad.isEmpty())
    }
}
