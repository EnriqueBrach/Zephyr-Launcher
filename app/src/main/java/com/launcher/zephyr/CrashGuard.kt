package com.launcher.zephyr

import android.content.Context
import java.io.File

/**
 * A launcher must never crash-loop with "clear the app's data" as the only way out. This watches starts that never
 * got as far as home showing: the crash of a start still on its way counts, and on the third one in a row the next
 * start begins clean instead — settings and layout back to their defaults (the welcome again), so the launcher opens.
 * Nothing is lost: the daily automatic backups (files/auto-backup*.json) survive, and Settings → Backup & restore
 * brings the setup back once home is up.
 *
 * A crash after home has shown ([launched]) never counts: a bug in some screen must not wipe a working setup, and a
 * start that reaches home can always be left and re-entered, so a loop there isn't a locked-out launcher.
 */
object CrashGuard {
    private const val FILE = "guard"
    private const val CRASHES = "startupCrashes"
    /** True from a start's first line until home shows or the process dies: only then does a crash count. */
    private const val LAUNCHING = "launching"
    /** Starts that may fail in a row before the next one begins clean. */
    private const val LIMIT = 3

    /** The handler, installed once per process before any activity can crash (ZephyrApp.onCreate). */
    fun install(app: android.app.Application) {
        val system = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val g = app.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                if (g.getBoolean(LAUNCHING, false)) {
                    val n = g.getInt(CRASHES, 0) + 1
                    g.edit().putInt(CRASHES, n).putBoolean(LAUNCHING, false).commit()
                    android.util.Log.e("Zephyr", "crash while starting ($n in a row)", e)
                }
            } catch (_: Exception) {}
            system?.uncaughtException(t, e)
        }
    }

    /** A start begins (MainActivity.onCreate's first line). Third crash in a row: the next start is a clean one. */
    fun startup(context: Context) {
        val g = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (g.getInt(CRASHES, 0) >= LIMIT) {
            android.util.Log.w("Zephyr", "crash loop at startup: starting clean (the automatic backups are kept)")
            (Store.FILES + "usage").forEach { f ->
                runCatching { context.getSharedPreferences(f, Context.MODE_PRIVATE).edit().clear().commit() }
            }
            runCatching { File(context.filesDir, "layout-unreadable.json").delete() }
            g.edit().putInt(CRASHES, 0).commit()
        }
        // Patch 8: apply, not commit — a launcher's boot start is a race, and this write used to fsync
        // on the critical path before the first frame. A crash in the first milliseconds could miss the
        // flag once; a loop that lasts (the guard's whole point) still counts every start after.
        g.edit().putBoolean(LAUNCHING, true).apply()
    }

    /** Home is showing: this start made it, and nothing from now on counts towards the loop. */
    fun launched(context: Context) {
        runCatching { context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putInt(CRASHES, 0).putBoolean(LAUNCHING, false).apply() }
    }
}

/** The application: nothing but the crash guard, installed before anything else in the process can fail. */
class ZephyrApp : android.app.Application() {
    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)
    }
}
