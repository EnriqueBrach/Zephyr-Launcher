package com.launcher.zephyr

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.UserManager

/**
 * Zephyr 1.1.1: the boot warm-up. A launcher's worst start is the boot one: the system resolves home while the
 * device is still waking, some skins draw their own app until the default preference lands (see the HOME
 * intent-filter's priority), and the launcher that has its first frame ready first wins. So when the boot
 * broadcast arrives, Zephyr wakes the process and warms everything home needs: the stored layout and settings
 * are read into the page cache, the app list is asked for once, and labels and the first screens of icons are
 * decoded into the caches AppRepo shares with home's own repo (its companion). When home's first frame comes,
 * nothing is left to read or decode — the device launcher never gets drawn first.
 *
 * Every step is safe to repeat, and safe to lose (a boot without the broadcast is just a normal cold start).
 * The receiver is not directBootAware on purpose: before the user unlocks, credential-encrypted storage —
 * everything this reads — isn't there yet.
 */
class BootWarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "android.intent.action.HTC_QUICKBOOT_POWERON" -> {}
            else -> return
        }
        val pending = goAsync()
        val exec = java.util.concurrent.Executors.newSingleThreadExecutor()
        exec.execute {
            try { warm(context.applicationContext) } catch (_: Throwable) {
            } finally { runCatching { pending.finish() }; exec.shutdown() }
        }
    }

    /** The whole drawer, in memory, before home is drawn once. Off the UI thread (see onReceive). */
    private fun warm(context: Context) {
        val la = context.getSystemService(LauncherApps::class.java)
        val um = context.getSystemService(UserManager::class.java)
        if (la == null || um == null) return
        val store = Store(context)
        val looks = Looks(context)
        val repo = AppRepo(context, store, la, um)
        repo.restyle(Icons(context, looks))
        repo.loadApps()
        repo.warmDrawer(looks.int("drawerCols"), looks.int("drawerRows"))
    }
}
