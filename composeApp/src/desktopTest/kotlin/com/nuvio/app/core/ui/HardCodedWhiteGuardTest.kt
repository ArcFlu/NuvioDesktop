package com.nuvio.app.core.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Fails when a non-player source file gains hard-coded white color literals beyond the recorded
 * baseline (desktopTest/resources/hardcoded-white-baseline.txt). Use themeWhite() or theme tokens so
 * light themes stay readable; if white is right (over images/scrims), raise the baseline on purpose.
 */
class HardCodedWhiteGuardTest {
    private val pattern = Regex("""Color\.White|Color\(0xFFFFFFFF\)|Color\(0xFFF5F7F8\)|Color\(0xFFF5F5F5\)""")

    @Test
    fun noNewHardCodedWhiteOutsidePlayer() {
        val root = listOf("src/commonMain/kotlin", "composeApp/src/commonMain/kotlin")
            .map(::File).first { it.isDirectory }
        val baseline = javaClass.classLoader.getResourceAsStream("hardcoded-white-baseline.txt")!!
            .bufferedReader().readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .associate { it.substringBeforeLast('=') to it.substringAfterLast('=').toInt() }

        val violations = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .map { it.relativeTo(root).invariantSeparatorsPath to it }
            .filter { (rel, _) -> "/features/player/" !in rel && "/features/p2p/" !in rel }
            .mapNotNull { (rel, file) ->
                val count = pattern.findAll(file.readText()).count()
                val allowed = baseline[rel] ?: 0
                if (count > allowed) "$rel: $count hard-coded white literals, baseline allows $allowed" else null
            }
            .toList()

        assertTrue(violations.isEmpty(), "New hard-coded white colors outside the player:\n" + violations.joinToString("\n"))
    }
}
