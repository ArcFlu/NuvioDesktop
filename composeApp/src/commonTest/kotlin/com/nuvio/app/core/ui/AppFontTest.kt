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
            listOf(null, "RedVid Sans", "Netflix Sans", "Fira Code", "Hack", "Inconsolata"),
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
                AppFont.REDVID_SANS -> {
                    assertNull(font.bundledFonts())
                    assertTrue(redvidFontPaths().isNotEmpty())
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
        assertEquals(AppFont.REDVID_SANS, AppFont.fromName(null))
        assertEquals(AppFont.REDVID_SANS, AppFont.fromName("COMIC_SANS"))
        assertEquals(AppFont.DEFAULT, AppFont.fromName("DEFAULT"))
        assertEquals(AppFont.HACK, AppFont.fromName("HACK"))
    }

    @Test
    fun netflixSansFallsBackWhenFilesAreAbsent() = runTest {
        assertNull(loadNetflixFamily { throw IllegalStateException("missing resource $it") })
    }

    @Test
    fun redvidSansFallsBackWhenFilesAreAbsent() = runTest {
        assertNull(loadRedvidFamily { throw IllegalStateException("missing resource $it") })
    }

    @Test
    fun netflixFilesAreGitignoredSoCleanClonesBuild() {
        val gitignore = listOf(".gitignore", "../.gitignore").map(::File).first { it.isFile }.readText()
        assertTrue("composeApp/src/commonMain/composeResources/files/fonts/netflix/" in gitignore)
    }
}
