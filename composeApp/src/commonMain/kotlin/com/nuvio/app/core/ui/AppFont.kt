package com.nuvio.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.font.Font as FontSpec
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.app_font_fira_code_bold
import nuvio.composeapp.generated.resources.app_font_fira_code_regular
import nuvio.composeapp.generated.resources.app_font_hack_bold
import nuvio.composeapp.generated.resources.app_font_hack_regular
import nuvio.composeapp.generated.resources.app_font_inconsolata_bold
import nuvio.composeapp.generated.resources.app_font_inconsolata_regular
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.FontResource

enum class AppFont(val label: String?) {
    DEFAULT(null),
    REDVID_SANS("RedVid Sans"),
    NETFLIX_SANS("Netflix Sans"),
    FIRA_CODE("Fira Code"),
    HACK("Hack"),
    INCONSOLATA("Inconsolata");

    companion object {
        fun fromName(name: String?): AppFont = entries.firstOrNull { it.name == name } ?: REDVID_SANS
    }
}

/** Platform hook: build a family from raw font bytes (weight to bytes). Null where unsupported. */
internal expect fun fontFamilyFromBytes(key: String, files: List<Pair<FontWeight, ByteArray>>): FontFamily?

// Netflix Sans is proprietary; its files are gitignored and only exist in private local builds.
private val netflixFiles = listOf(
    FontWeight.Light to "files/fonts/netflix/NetflixSans-Light.otf",
    FontWeight.Normal to "files/fonts/netflix/NetflixSans-Medium.otf",
    FontWeight.Medium to "files/fonts/netflix/NetflixSans-Medium.otf",
    FontWeight.SemiBold to "files/fonts/netflix/NetflixSans-Bold.otf",
    FontWeight.Bold to "files/fonts/netflix/NetflixSans-Bold.otf",
)

// RedVid Sans: custom font committed under files/fonts/redvid (no Regular weight, so Light stands in).
private val redvidFiles = listOf(
    FontWeight.Light to "files/fonts/redvid/RedVidSans-Light.otf",
    FontWeight.Normal to "files/fonts/redvid/RedVidSans-Light.otf",
    FontWeight.Medium to "files/fonts/redvid/RedVidSans-Medium.otf",
    FontWeight.SemiBold to "files/fonts/redvid/RedVidSans-Bold.otf",
    FontWeight.Bold to "files/fonts/redvid/RedVidSans-Bold.otf",
)

internal fun redvidFontPaths(): List<Pair<FontWeight, String>> = redvidFiles

/** Null when the RedVid Sans files are missing (clean clone), so the caller uses the default font. */
internal suspend fun loadRedvidFamily(read: suspend (String) -> ByteArray): FontFamily? = runCatching {
    fontFamilyFromBytes("redvid-sans", redvidFiles.map { (weight, path) -> weight to read(path) })
}.getOrNull()

/** Bundled (committed, OFL) font files per option; null for DEFAULT and for the private Netflix Sans. */
internal fun AppFont.bundledFonts(): List<Pair<FontWeight, FontResource>>? = when (this) {
    AppFont.FIRA_CODE -> listOf(
        FontWeight.Normal to Res.font.app_font_fira_code_regular,
        FontWeight.SemiBold to Res.font.app_font_fira_code_bold,
        FontWeight.Bold to Res.font.app_font_fira_code_bold,
    )
    AppFont.HACK -> listOf(
        FontWeight.Normal to Res.font.app_font_hack_regular,
        FontWeight.SemiBold to Res.font.app_font_hack_bold,
        FontWeight.Bold to Res.font.app_font_hack_bold,
    )
    AppFont.INCONSOLATA -> listOf(
        FontWeight.Normal to Res.font.app_font_inconsolata_regular,
        FontWeight.SemiBold to Res.font.app_font_inconsolata_bold,
        FontWeight.Bold to Res.font.app_font_inconsolata_bold,
    )
    AppFont.DEFAULT, AppFont.NETFLIX_SANS, AppFont.REDVID_SANS -> null
}

internal fun netflixFontPaths(): List<Pair<FontWeight, String>> = netflixFiles

/** Null when the private Netflix Sans files are missing (clean clone), so the caller uses the default font. */
internal suspend fun loadNetflixFamily(read: suspend (String) -> ByteArray): FontFamily? = runCatching {
    fontFamilyFromBytes("netflix-sans", netflixFiles.map { (weight, path) -> weight to read(path) })
}.getOrNull()

@Composable
internal fun rememberAppFontFamily(font: AppFont, default: FontFamily): FontFamily {
    val bundled = font.bundledFonts()
    if (bundled != null) {
        return FontFamily(bundled.map { (weight, resource) -> Font(resource, weight, FontStyle.Normal) })
    }
    if (font == AppFont.NETFLIX_SANS) {
        val loaded by produceState<FontFamily?>(null) { value = loadNetflixFamily { Res.readBytes(it) } }
        return loaded ?: default
    }
    if (font == AppFont.REDVID_SANS) {
        val loaded by produceState<FontFamily?>(null) { value = loadRedvidFamily { Res.readBytes(it) } }
        return loaded ?: default
    }
    return default
}
