package com.launcher.zephyr

import org.junit.Assert.assertEquals
import org.junit.Test

class IconCacheTest {
    // Patch 2 bounds: a sixty-fourth of the heap, clamped to 40..72 icons (about 4.5-8 MB at ~110 kB each).
    @Test
    fun capacityScalesWithTheHeapAndStaysBounded() {
        assertEquals(40, iconCacheCapacity(64L * 1024 * 1024))     // a sixty-fourth is 1 MB: floored
        assertEquals(40, iconCacheCapacity(256L * 1024 * 1024))    // 3.8 MB at ~110 kB each: floored
        assertEquals(72, iconCacheCapacity(512L * 1024 * 1024))    // capped, however large the heap
        assertEquals(72, iconCacheCapacity(4L * 1024 * 1024 * 1024))
    }
}
