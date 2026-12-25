package eu.wedgess.piholecontrol.architecture

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/** Dependencies point inwards: the screens and the storage know the domain, and the domain knows neither. */
class LayerBoundaryTest {

    @Test
    fun `the domain depends on no other layer and on no Android UI`() = assertNoImports(
        layer = "domain",
        forbidden = listOf(
            "$APP.data.",
            "$APP.presentation.",
            "$APP.di.",
            "android.",
            "androidx.",
            "io.ktor.client."
        )
    )

    @Test
    fun `the data layer does not depend on the screens`() =
        assertNoImports(layer = "data", forbidden = listOf("$APP.presentation."))

    @Test
    fun `the screens do not reach into the data layer`() =
        assertNoImports(layer = "presentation", forbidden = listOf("$APP.data."))

    private fun assertNoImports(layer: String, forbidden: List<String>) {
        val sources = File(MAIN_SOURCES, layer).walk().filter { it.extension == "kt" }.toList()
        assertThat(sources).isNotEmpty()

        val violations = sources.flatMap { source ->
            source.readLines()
                .filter { line -> forbidden.any { line.startsWith("import $it") } }
                .map { "${source.name}: $it" }
        }

        assertWithMessage(violations.joinToString("\n")).that(violations).isEmpty()
    }

    private companion object {
        const val APP = "eu.wedgess.piholecontrol"
        const val MAIN_SOURCES = "src/main/java/eu/wedgess/piholecontrol"
    }
}
