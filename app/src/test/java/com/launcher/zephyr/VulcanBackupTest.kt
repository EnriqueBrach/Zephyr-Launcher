package com.launcher.zephyr

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A Vulcan backup restores and imports (patch 4): Zephyr was built from Vulcan, and its backup is the same readable
 * shape under the older "vulcan-backup" names. Both formats must decode, and a file of neither name must not.
 */
class VulcanBackupTest {
    private val items = listOf(Item(0, 0, 0, pkg = "a", cls = "A"), Item(DOCK, 0, 0, pkg = "b", cls = "B"))

    private fun format2() = JSONObject()
        .put("format", "vulcan-backup-2")
        .put("settings", JSONObject(mapOf("cols" to "6")))
        .put("home", JSONObject().put("sub", 1).put("pages", 1).put("defaultPage", 0)
            .put("items", JSONArray(items.map { it.toReadable() })))
        .put("data", JSONObject().put("hidden", JSONArray(listOf("a/A/0"))).put("custom", JSONObject("""{"b/B/0":{"label":"Mail","icon":""}}""")))
        .toString()

    private fun format1() = JSONObject()
        .put("format", "vulcan-backup-1")
        .put("layout", JSONObject().put("items", itemsToJson(items)).put("version", "2").put("sub", "1"))
        .put("looks", JSONObject().put("cols", "6"))
        .put("data", JSONObject().put("hidden", """["a/A/0"]"""))
        .toString()

    /** [d]'s value, said with what it dropped when it's null, so a failure names its case. */
    private fun <T> ok(d: Decoded<T>): T = assertNotNull(d.dropped.joinToString(), d.value).let { d.value!! }

    @Test
    fun aVulcanBackup2DecodesLikeAZephyrOne() {
        val (files, rejected) = ok(decodeBackup(format2()))
        assertEquals(emptyList<String>(), rejected)
        val stored = files.getValue("layout")
        assertEquals(items, ok(decodeLayout(stored["items"], stored["version"], stored["sub"], stored["pages"], stored["defaultPage"])).items)
    }

    @Test
    fun aVulcanBackup1DecodesLikeAZephyrOne() {
        val (files, _) = ok(decodeBackup(format1()))
        assertNotNull(files["layout"])
        assertEquals("6", files.getValue("looks")["cols"])
    }

    @Test
    fun aBackupOfNoKnownNameIsRefused() {
        assertNull(decodeBackup(format2().replace("vulcan-backup-2", "something-else-backup-9")).value)
        assertNull(decodeBackup("""{"format":"vulcan-backup-9"}""").value)
        assertNull(decodeBackup("not json at all").value)
    }

    @Test
    fun theLayoutAVulcanBackupHoldsIsWhatALoadReads() {
        // The newest readable automatic backup stands in for an unreadable layout: a Vulcan backup file must serve.
        val stored = ok(Decoded(backupLayout(format2())))
        assertEquals(items, stored.items)
        assertTrue(stored.sub == 1 || stored.sub == 2)
    }
}
