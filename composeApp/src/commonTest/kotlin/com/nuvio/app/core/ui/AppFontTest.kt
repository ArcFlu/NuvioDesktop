package com.nuvio.app.core.ui

import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppFontTest {
    @Test
    fun optionLabelsAreExact() {
        assertEquals(
            listOf(null, "Netflix Sans", "Fira Code", "Hack", "Inconsolata"),
            AppFont.entries.map { it.label },
        )
    }

    @Test
    fun everyOptionResolvesToABundledFamilyOrAKnownFallback() {
        AppFont.entries.forEach { font ->
            when (font) {
                AppFont.DEFAULT -> assertNull(font.bundledFonts())
                AppFont.NETFLIX_SANS -> {
                    assertNull(font.bundledFonts())
                    assertTrue(netflixFontPaths().isNotEmpty())
                }
                else -> {
                    val weights = assertNotNull(font.bundledFonts(), "$font").map { it.first }
                    assertTrue(FontWeight.Normal in weights && FontWeight.Bold in weights, "$font needs Normal and Bold")
                }
            }
        }
    }

    @Test
    fun unknownStoredNameMapsToDefault() {
        assertEquals(AppFont.DEFAULT, AppFont.fromName(null))
        assertEquals(AppFont.DEFAULT, AppFont.fromName("COMIC_SANS"))
        assertEquals(AppFont.HACK, AppFont.fromName("HACK"))
    }

    @Test
    fun netflixSansFallsBackWhenFilesAreAbsent() = runTest {
        assertNull(loadNetflixFamily { throw IllegalStateException("missing resource $it") })
    }

    @Test
    fun netflixFilesAreGitignoredSoCleanClonesBuild() {
        val gitignore = listOf(".gitignore", "../.gitignore").map(::File).first { it.isFile }.readText()
        assertTrue("composeApp/src/commonMain/composeResources/files/fonts/netflix/" in gitignore)
    }
}
