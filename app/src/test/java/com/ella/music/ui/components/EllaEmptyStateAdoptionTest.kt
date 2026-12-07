package com.ella.music.ui.components

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guard test for the shared empty-state rollout and the colour-token convergence.
 *
 * The pages that own an empty state must use [EllaEmptyState] instead of drawing their own
 * text, and they must not spell out colours any more. The sources are read directly (no
 * instrumentation) so this runs as a plain JVM unit test.
 */
class EllaEmptyStateAdoptionTest {

    private fun moduleFile(relative: String): File {
        // Gradle runs unit tests with the module dir as the working dir; fall back to repo-root.
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("Cannot locate $relative from ${File(".").absolutePath}")
    }

    private fun source(relative: String): String =
        moduleFile("src/main/java/com/ella/music/$relative").readText()

    private val pagesWithEmptyState = listOf(
        "ui/home/DashboardHomeScreen.kt",
        "ui/folder/FolderScreen.kt",
        "ui/album/AlbumScreen.kt",
        "ui/artist/ArtistListScreen.kt",
        "ui/playlist/PlaylistDetailScreenComponents.kt"
    )

    private val pagesWithoutRawColors = pagesWithEmptyState + "ui/search/LibrarySearchScreen.kt"

    @Test
    fun everyEmptyStatePageUsesTheSharedComponent() {
        pagesWithEmptyState.forEach { path ->
            val text = source(path)
            assertTrue("$path must use EllaEmptyState", text.contains("EllaEmptyState("))
        }
    }

    @Test
    fun thePagesDoNotHardcodeColoursAnyMore() {
        pagesWithoutRawColors.forEach { path ->
            val text = source(path)
            assertTrue("$path must not contain a raw Color(0x...) literal", !text.contains("Color(0x"))
            assertTrue("$path must not contain the legacy error red", !text.contains("0xFFE5484D"))
        }
    }

    @Test
    fun theSharedSurfacesUseTheThemeErrorColour() {
        val surfaces = source("ui/components/EllaMiuixSurfaces.kt")
        assertTrue("EllaMiuixSurfaces must not hardcode the error red", !surfaces.contains("0xFFE5484D"))
        assertTrue("EllaMiuixSurfaces must take the error colour from the tokens", surfaces.contains("tokens.error"))
    }
}
