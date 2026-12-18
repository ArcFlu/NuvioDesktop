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

enum class AppFont(val label: String?) {
    DEFAULT(null),
    NETFLIX_SANS("Netflix Sans"),
    FIRA_CODE("Fira Code"),
    HACK("Hack"),
    INCONSOLATA("Inconsolata");

    companion object {
        fun fromName(name: String?): AppFont = entries.firstOrNull { it.name == name } ?: DEFAULT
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

@Composable
internal fun rememberAppFontFamily(font: AppFont, default: FontFamily): FontFamily = when (font) {
    AppFont.DEFAULT -> default
    AppFont.FIRA_CODE -> FontFamily(
        Font(Res.font.app_font_fira_code_regular, FontWeight.Normal, FontStyle.Normal),
        Font(Res.font.app_font_fira_code_bold, FontWeight.SemiBold, FontStyle.Normal),
        Font(Res.font.app_font_fira_code_bold, FontWeight.Bold, FontStyle.Normal),
    )
    AppFont.HACK -> FontFamily(
        Font(Res.font.app_font_hack_regular, FontWeight.Normal, FontStyle.Normal),
        Font(Res.font.app_font_hack_bold, FontWeight.SemiBold, FontStyle.Normal),
        Font(Res.font.app_font_hack_bold, FontWeight.Bold, FontStyle.Normal),
    )
    AppFont.INCONSOLATA -> FontFamily(
        Font(Res.font.app_font_inconsolata_regular, FontWeight.Normal, FontStyle.Normal),
        Font(Res.font.app_font_inconsolata_bold, FontWeight.SemiBold, FontStyle.Normal),
        Font(Res.font.app_font_inconsolata_bold, FontWeight.Bold, FontStyle.Normal),
    )
    AppFont.NETFLIX_SANS -> {
        val loaded by produceState<FontFamily?>(null) {
            value = runCatching {
                fontFamilyFromBytes(
                    "netflix-sans",
                    netflixFiles.map { (weight, path) -> weight to Res.readBytes(path) },
                )
            }.getOrNull()
        }
        loaded ?: default
    }
}
