package com.launcher.zephyr

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the two starts of every launch against the patch 4 regression: `Looks` read its own `prefs` property
 * through a member function from inside that property's initializer, where the field is still null — the
 * launcher died before its first frame ("continúa fallando" on every start, a fresh install included).
 */
class StartupGuardTest {
    /** The Kotlin source of the main tree, by file name, without comments (a comment may name the function). */
    private fun source(name: String): String {
        val raw = File("src/main/java/com/launcher/zephyr/$name").readText()
        return raw.replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "").replace(Regex("//.*"), "")
    }

    /**
     * The initializer block of [Looks.prefs] must read on its own receiver (getString on the apply receiver), never
     * through [Looks.stored] — that member touches `this.prefs`, which is null until the initializer completes.
     */
    @Test
    fun looksPrefsInitializerReadsOnItsReceiver() {
        val src = source("Looks.kt")
        val start = src.indexOf("private val prefs = ")
        assertTrue("Looks.prefs declaration found", start >= 0)
        val open = src.indexOf('{', start)
        var depth = 0
        var end = open
        while (end < src.length) {
            when (src[end]) { '{' -> depth++; '}' -> { depth--; if (depth == 0) break } }
            end++
        }
        val block = src.substring(open, end + 1)
        assertTrue("initializer keeps the receiver read with its ClassCastException fall-back",
            block.contains("getString(\"homeButton\""))
        assertTrue("initializer must not call Looks.stored (it reads prefs, still null mid-initialization)",
            !block.contains("stored("))
    }

    /** The application class is declared in the manifest, so the crash guard is installed before anything else. */
    @Test
    fun manifestNamesTheApplicationClass() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue("android:name=\".ZephyrApp\" in the manifest", manifest.contains("android:name=\".ZephyrApp\""))
        assertTrue("ZephyrApp exists and installs the guard", source("CrashGuard.kt").contains("class ZephyrApp"))
    }
}
