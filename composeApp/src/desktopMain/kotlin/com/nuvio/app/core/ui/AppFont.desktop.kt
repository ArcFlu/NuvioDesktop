package com.nuvio.app.core.ui

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

internal actual fun fontFamilyFromBytes(key: String, files: List<Pair<FontWeight, ByteArray>>): FontFamily? =
    FontFamily(files.map { (weight, bytes) -> Font("$key-${weight.weight}", bytes, weight) })
