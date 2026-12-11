package com.launcher.zephyr

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import org.json.JSONObject


/** A launchable app from any profile (personal or work). [serial] is the profile's UserManager serial number. */
class App(val info: LauncherActivityInfo, val serial: Long, labelOf: (App) -> String) {
    val pkg: String = info.componentName.packageName
    val cls: String = info.componentName.className
    val key = appKey(pkg, cls, serial)
    /** The app's own label. Cached: each LauncherActivityInfo.getLabel() loads the app's resources, and sorting asks often. */
    val title: String by lazy(LazyThreadSafetyMode.NONE) { labelOf(this) }
}

/**
 * How many finished icons (about 110 kB each) the in-memory cache holds. Patch 2 tightens the bounds for the
 * 25 MB RAM budget: roughly a sixty-fourth of the heap, between 40 and 72 icons (about 4.5 to 8 MB), which is
 * still one to two drawer screens plus home. The drawer prefetches the next screen off the UI thread and the
 * disk cache serves the rest, so a smaller cache trades a little decode work for a lot of memory.
 */
fun iconCacheCapacity(maxMemoryBytes: Long): Int =
    ((maxMemoryBytes / 64) / (110 * 1024)).coerceIn(40, 72).toInt()

/** Icons kept in memory while home is hidden: about the home screen's own icons, so coming back draws at once. */
const val ICONS_KEPT_HIDDEN = 32

/**
 * The installed apps of every profile, with their labels, icons and shortcuts. Owns the icon caches.
 * [context] is the home activity: icons are drawn for its resources (density, night mode).
 */
class AppRepo(private val context: Context, private val store: Store, private val launcherApps: LauncherApps, private val um: UserManager) {
    private val resources get() = context.resources
    private val packageManager get() = context.packageManager
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())
    private lateinit var icons: Icons

    /**
     * New settings: [icons] draws from now on. Follow with [loadApps]. Only a change that shapes icons
     * ([Icons.signature]) drops the ones held: any other setting keeps them, so home isn't drawn from disk again (#100).
     */
    fun restyle(icons: Icons) = synchronized(this) {
        val same = ::icons.isInitialized && this.icons.signature == icons.signature
        this.icons = icons
        if (same) return@synchronized
        appCache = AppCache(context, icons.signature)
        generation++
        restyled = true
    }
    /** [restyle] changed how icons look, and [loadApps] hasn't dropped the old ones yet. */
    private var restyled = false
    /** Counts [restyle]s: an icon the worker thread began in the old style must not land in the new style's cache. */
    private var generation = 0

    /** Memory pressure: drops every icon held in memory ([all]) or all but the [ICONS_KEPT_HIDDEN] used last. The disk cache stays. */
    fun trim(all: Boolean) {
        if (all) iconCache.evictAll() else iconCache.trimToSize(ICONS_KEPT_HIDDEN)
    }

    /** The launcher activities of [pkg] in profile [user]. */
    fun activities(pkg: String, user: UserHandle) = launcherApps.getActivityList(pkg, user).map { App(it, serial(user), appCache::label) }

    /** The packages whose icon shows today's date. */
    val datedPackages get() = dateIcons.keys.map { it.substringBefore('/') }.distinct()

    companion object {
        // Zephyr 1.1.1: labels and decoded icons are shared by every AppRepo in the process, so the boot warm-up
        // (BootWarm, on the boot broadcast) fills them once and home's own repo opens with the drawer already in
        // memory — one decode per icon per boot, not one per repo. Both are bounded and thread-safe.
        /** Patch 3: labels held in memory, filled by [prefetchLabels] on the worker thread, so sorting the drawer never
         *  opens an app's APK on the UI thread. A string per app: a few kilobytes for a hundred apps, not a megabyte. */
        private val labels = java.util.concurrent.ConcurrentHashMap<String, String>()

        /** Each label already in search form ("Wi-Fi" → "wifi"), warmed alongside [labels]: a keystroke then
         *  scores every app against a ready string instead of normalizing every label again. */
        private val searchForms = java.util.concurrent.ConcurrentHashMap<String, String>()

        /** Memory's icon cache (LruCache locks internally), shared with the boot warm-up like [labels]. */
        private val iconCache = android.util.LruCache<String, Drawable>(iconCacheCapacity(Runtime.getRuntime().maxMemory()))
    }

    /** Warms labels off the UI thread, in batches: an icon a drawer bind asks for gets through between
     *  two batches instead of waiting behind the whole list. */
    fun prefetchLabels(apps: Collection<App>) {
        val missing = apps.filter { !labels.containsKey(it.key) }
        if (missing.isEmpty()) return
        fun step(from: Int) {
            labelLoader.execute {
                val end = minOf(from + 16, missing.size)
                for (i in from until end) runCatching { val a = missing[i]; if (!labels.containsKey(a.key)) labels[a.key] = label(a) }
                if (end < missing.size) step(end)
            }
        }
        step(0)
    }

    /** Drops held labels: a package change, a rename or a restore invalidates them, and [prefetchLabels] fills them again. */
    private fun forgetLabels(keys: Collection<String>) {
        keys.forEach(labels::remove)
        keys.forEach(searchForms::remove)
    }

    var apps = mapOf<String, App>()
        private set
    var customs = JSONObject()
        private set
    private val iconLoader = java.util.concurrent.Executors.newSingleThreadExecutor()

    /** Labels warm on their own single thread: a batch never queues behind icon decodes, so "labels ready"
     *  lands in fractions of a second even with a cold cache — the wait that used to hold the drawer with a
     *  blank grid (or, worse, the stand-in list the real names then re-sorted in front of the user). */
    private val labelLoader = java.util.concurrent.Executors.newSingleThreadExecutor()
    /** Icons and labels kept on disk across starts, so loading them doesn't open every app's APK. Set with [icons]. */
    private lateinit var appCache: AppCache
    /** The slow full-device scans (the date-icon sweep reads every app's meta-data) run on their own
     *  thread: they used to queue on the icon loader AHEAD of the drawer's first decodes, and a cold
     *  start spent its first seconds scanning while the first screen waited — the "icons appear
     *  seconds later" the user felt. HiOS/Launcher3 keep the same division: the heavy passes of
     *  LoaderTask never block an icon bind. */
    private val slowScan = java.util.concurrent.Executors.newSingleThreadExecutor()

    // ---------------------------------------------------------------------------------------------
    // Icons off the UI thread — the API every surface binds through.
    //
    // The drawer (and home) bind on the UI thread, where one decode is one dropped frame. So a view
    // never calls [icon] directly: [icon] is the worker's method, it resolves the dynamic icon and
    // decodes the on-disk [AppCache] bitmap when the memory cache is cold. Patch 7 closes the hole a
    // fling exposed: the fast paths answered a cache hit by calling the resolver again, and the
    // resolver reads the cache itself — so between the two reads the drawer's own prefetch (which
    // fills the cache to its bounds mid-fling) could evict the very entry that was just checked, and
    // the resolver fell into its decode body on the main thread, row after row, with the icon "already
    // cached". Now a bind reads the cache once and draws what it read, whatever the cache does next;
    // the resolver is worker-only, and a key being decoded is never queued twice ([inFlight]):
    //  · a bind uses [iconLater]: the icon draws at once when it's in memory; when it isn't, a blank
    //    goes up and the callback lands on the UI thread when the worker has it — mid-fling included,
    //    and only into the view that still shows that app (the caller keeps a bound-key check);
    //  · a row reappearing while its icon is still loading joins the waiters instead of queueing the
    //    same decode again: the single-thread loader runs each icon once, and a fling doesn't wait
    //    behind repeats of work already under way;
    //  · folders compose with [folderFace]; lists keep the next screen warm with [prefetchIcons]
    //    (the drawer's grid calls it once per row) or [warmDrawer];
    //  · labels follow the same rule — see [label]: on the UI thread it reads memory only, and
    //    [awaitLabels] says when the whole list has warmed, so a surface can redraw once, not per app.
    // ---------------------------------------------------------------------------------------------

    /** [a]'s icon if it's in memory; else null, and [ready] gets it on the UI thread once loaded off it. */
    fun iconLater(a: App, ready: (Drawable) -> Unit): Drawable? =
        iconCache.get(a.key)?.let { shown(a, it) } ?: null.also { loadIcon(a, ready) }

    /** [a]'s icon when it's already in memory, so the caller draws it at once; null when the worker must decode it. */
    fun iconIfCached(a: App): Drawable? = iconCache.get(a.key)?.let { shown(a, it) }

    /** The cached icon as [a]'s profile shows it: a paused work profile draws greyed (the cache holds icons plain). */
    private fun shown(a: App, d: Drawable) =
        if (spaces.state(a.info.user) == SpaceState.OFF) greyed(d.constantState?.newDrawable(resources) ?: d) else d

    /** Decodes in progress, by key: a fling rebinds rows and re-prefetches screens, and the repeats used to
     *  queue the same decode again — each one behind the last on the single-thread loader, so icons landed
     *  late and a scroll waited on work it had already asked for. */
    private val inFlight = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Callbacks waiting on each in-flight decode; a bind that lands mid-load joins instead of requeueing. */
    private val waiters = java.util.concurrent.ConcurrentHashMap<String, MutableList<(Drawable) -> Unit>>()

    /** Decodes [a] once on the worker; [ready] and every callback joined meanwhile run on the UI thread when it lands. */
    private fun loadIcon(a: App, ready: ((Drawable) -> Unit)? = null) {
        if (ready != null) waiters.getOrPut(a.key) { java.util.Collections.synchronizedList(mutableListOf<(Drawable) -> Unit>()) }.add(ready)
        if (!inFlight.add(a.key)) return
        iconLoader.execute {
            val d = runCatching { baseIcon(a) }.getOrNull()
            inFlight.remove(a.key)
            val joined = waiters.remove(a.key).orEmpty()
            if (d != null) ui.post {
                joined.forEach { runCatching { it(shown(a, d)) } }
                checkIconWaits() // whole-set waits (the drawer's icon gate) see this landing
            }
        }
    }

    /** A folder's faces ([apps]' icons) decoded on the worker; [ready] composes and draws on the UI thread. */
    fun folderFace(apps: List<App>, ready: (List<Drawable>) -> Unit) {
        if (apps.isEmpty()) { ready(emptyList()); return }
        iconLoader.execute { ready(apps.map { icon(it) }) }
    }

    /** Keeps [apps]' icons coming on the worker: a surface calls it ahead of the scroll, so the decode is
     *  done before the view that wants it is bound. A decode already under way isn't queued again: the
     *  drawer calls this once per row, and a fling used to queue the same screen behind itself. */
    fun prefetchIcons(apps: Collection<App>) {
        val missing = apps.filter { iconCache.get(it.key) == null }
        if (missing.isNotEmpty()) missing.forEach { loadIcon(it) }
    }

    /**
     * The first screens of the drawer warm entirely on the worker thread — labels first (in label order, the
     * order the drawer shows), then their icons. Nothing here runs on the UI thread, so the first swipe on a phone
     * with a hundred apps costs no sort, no disk read and no decode. In batches of eight: an icon the drawer asks for
     * while the warming is under way gets through between batches instead of waiting behind all of them.
     */
    fun warmDrawer(cols: Int, rows: Int, locale: java.util.Locale = java.util.Locale.getDefault()) {
        // Patch 8: warm everything the cache can hold, not just two screens — the drawer's first swipes then
        // draw wholly from memory even with a hundred apps. Still bounded by the cache: warming past what
        // fits would evict the list's beginning to hold its end.
        val n = maxOf((cols * rows * 2).coerceAtLeast(32), iconCacheCapacity(Runtime.getRuntime().maxMemory()))
        fun step(start: Int) {
            iconLoader.execute {
                val list = apps.values.toMutableList().apply { sortWith(compareBy(labelOrder(locale)) { label(it) }) }
                prefetchLabels(list) // labels for the rest of the list too, while we're on the worker
                val end = minOf(start + 8, list.size, n)
                for (i in start until end) runCatching { loadIcon(list[i]) } // deduped with the bind path too
                if (end < n && end < list.size) step(end)
            }
        }
        step(0)
    }

    /** Whether every icon of [apps] is already in memory, so a surface binds them with no blanks. */
    fun iconsReady(apps: Collection<App>) = apps.all { iconCache.get(it.key) != null }

    /** One [awaitIcons] wait: the keys it is missing, and the body to run when the last of them lands. */
    private class IconWait(val keys: Set<String>, val body: () -> Unit)
    private val iconWaits = java.util.concurrent.CopyOnWriteArrayList<IconWait>()

    /** Runs [body] on the UI thread once every icon of [apps] is in memory — at once when they are — or after
     *  [ms] at the latest, so a surface that waits to show itself finished is never held by one slow decode. */
    fun awaitIcons(apps: Collection<App>, ms: Long, body: () -> Unit) {
        val keys = apps.map { it.key }.toSet()
        if (keys.all { iconCache.get(it) != null }) { body(); return }
        val wait = IconWait(keys, body)
        iconWaits.add(wait)
        ui.postDelayed({ if (iconWaits.remove(wait)) body() }, ms)
    }

    /** Whole-set waits whose icons have all landed; called on the UI thread as each icon lands. */
    private fun checkIconWaits() {
        iconWaits.filter { it.keys.all { k -> iconCache.get(k) != null } }
            .forEach { if (iconWaits.remove(it)) it.body() }
    }

    fun serial(user: UserHandle) = um.getSerialNumberForUser(user)
    private val ownSerial = um.getSerialNumberForUser(Process.myUserHandle())
    /** What [BadgeService.byPackage] lists the notifications of [pkg] in profile [user] under, so a work app doesn't badge its personal twin. */
    fun badgeKey(pkg: String, user: Long) = if (user == 0L || user == ownSerial) pkg else "$pkg#$user"

    fun userOf(serial: Long): UserHandle = um.getUserForSerialNumber(serial) ?: Process.myUserHandle()

    /** Profiles and hidden apps: what kind each profile is, whether it is on, and where an app may show. */
    val spaces = Spaces(um, launcherApps, store)

    /** [changed]: the only packages whose icons may have changed; null drops every cached icon. */
    fun loadApps(changed: Collection<String>? = null) {
        val profiles = launcherApps.profiles
        spaces.load(profiles)
        // A locked Private Space shows none of its apps, anywhere.
        apps = profiles.filter { it != spaces.privateUser || !spaces.privateLocked }.flatMap { user -> val s = serial(user); launcherApps.getActivityList(null, user).map { App(it, s, appCache::label) } } // one binder call per profile, not per app
            .filter { it.pkg != context.packageName }.associateBy { it.key }
        val customsWere = customs.toString()
        customs = store.obj("custom")
        if (changed == null) {
            // Held icons stay good unless their style or a custom icon (a restored backup) changed.
            if (restyled || customs.toString() != customsWere) iconCache.evictAll()
            if (customs.toString() != customsWere) searchForms.clear() // a rename's form, recomputed with its new name
            restyled = false
            appCache.keepOnly(apps.keys)
            // Patch 3: the date-icon scan (a queryIntentActivities over every app) never runs on the UI thread —
            // it asked for every app's meta-data at once, and on a slow phone that alone froze the first swipe.
            requestDateIcons()
        }
        else { iconCache.snapshot().keys.filter { it.substringBefore('/') in changed }.forEach(iconCache::remove); appCache.forget(changed); forgetLabels(changed) }
        // The labels of the whole list warm off the UI thread right away (see warmAllLabels).
        warmAllLabels()
    }

    /** Warms every label in ONE worker pass. The label loader has its own thread, so the 16-per-batch
     *  split bought nothing: one pass lands once, [labelsWarm] turns true as soon as the app cache —
     *  Zephyr's own app_icons.db, like Launcher3's — has answered for every app, and home and the
     *  drawer draw real names from their first frame. No stand-in list for the real one to re-sort
     *  in front of the user after another launcher's process kill. */
    fun warmAllLabels() {
        val list = apps.values.toList()
        labelsWarm = false
        if (list.isEmpty()) { labelsWarm = true; answerLabelWaiters(); return }
        labelLoader.execute {
            for (a in list) if (!labels.containsKey(a.key)) runCatching {
                val l = label(a); labels[a.key] = l; searchForms[a.key] = searchForm(l)
            }
            labelsWarm = true
            answerLabelWaiters()
        }
    }

    /**
     * Whether [item]'s package is gone for good: Android says it isn't installed for that profile, or the profile was
     * removed. Anything uncertain (on an unmounted SD card, mid-update, disabled, a paused or locked profile) counts as
     * there, so its icon comes back when the app does.
     */
    fun uninstalled(item: Item): Boolean {
        if (apps.values.any { it.pkg == item.pkg && it.serial == item.user }) return false
        val user = um.getUserForSerialNumber(item.user) ?: return true
        // A profile Zephyr can't ask about (Private Space while another launcher is the default home) answers "not found" for everything.
        if (user !in launcherApps.profiles || spaces.stateNow(user) != SpaceState.ON) return false
        return try {
            val info = launcherApps.getApplicationInfo(item.pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES, user)
            info != null && info.flags and android.content.pm.ApplicationInfo.FLAG_INSTALLED == 0
        } catch (e: PackageManager.NameNotFoundException) { true } catch (e: Exception) { false }
    }

    /**
     * A custom name wins, then a held label, then the cache. On the UI thread it stops after the memory map:
     * patch 6 found the drawer's first open of a session sorting and binding from the disk here — a stat and a
     * file read per app with a cold cache, on a stale entry even the app's whole APK — which was the hitch the
     * fling felt even with the icons already async. A label the warm pass hasn't reached shows as the package
     * name for a moment; [awaitLabels] tells the surface to redraw once the real ones have landed.
     */
    fun label(a: App): String {
        synchronized(customs) { customs.optJSONObject(a.key)?.optString("label")?.takeIf { it.isNotEmpty() } }?.let { labels[a.key] = it; return it }
        labels[a.key]?.let { return it }
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) return a.pkg
        return appCache.label(a).also { labels[a.key] = it }
    }

    /** [a]'s label already in search form ([searchForm]): the drawer's keystroke scoring reads it instead of
     *  normalizing every label again — the warm pass fills it alongside [labels], a miss computes it here. */
    fun searchFormOf(a: App): String = searchForms[a.key] ?: searchForm(label(a)).also { searchForms[a.key] = it }

    /** Whether every label of the current [apps] is in memory; [loadApps] resets it, [warmAllLabels] sets it. */
    @Volatile var labelsWarm = false
        private set
    private val labelWaiters = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()

    /** [body] runs on the UI thread once every label of the current [apps] is in memory; at once if they are.
     *  One warming pass answers with one callback, so a surface redraws once when the labels land, not per app. */
    fun awaitLabels(body: () -> Unit) {
        if (labelsWarm) { body(); return }
        synchronized(labelWaiters) { labelWaiters.add(body) }
    }

    private fun answerLabelWaiters() {
        val ws = synchronized(labelWaiters) { val l = labelWaiters.toList(); labelWaiters.clear(); l }
        ws.forEach { ui.post(it) }
    }
    /** A paused work profile's apps show greyed out, as in Launcher3 (#73). */
    fun icon(a: App): Drawable = baseIcon(a).let { d -> if (spaces.state(a.info.user) != SpaceState.OFF) d else greyed(d.constantState!!.newDrawable(resources)) }

    private fun greyed(d: Drawable) = d.mutate().apply {
        colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) }); alpha = 140
    }

    /** Each pinned shortcut's last real icon: a paused profile can't be asked for it, and just after it resumes it still can't (#103). */
    private val shortcutFaces = HashMap<String, Drawable.ConstantState>()

    fun shortcutFace(item: Item, s: ShortcutInfo?): Drawable? {
        val key = "${item.user}/${item.pkg}/${item.shortcutId}"
        s?.let { runCatching { launcherApps.getShortcutBadgedIconDrawable(it, resources.displayMetrics.densityDpi) }.getOrNull() }
            ?.let { d -> d.constantState?.let { shortcutFaces[key] = it } ?: return d }
        // Not seen since Zephyr started (#103): its app's icon, as Launcher3 shows it, not Android's generic one.
        val d = shortcutFaces[key]?.newDrawable(resources)
            ?: return userOf(item.user).let { u -> apps.values.firstOrNull { it.pkg == item.pkg && it.info.user == u } }?.let(::icon)
        return if (spaces.state(userOf(item.user)) == SpaceState.OFF) greyed(d) else d
    }

    /**
     * [b] held by the GPU only, where [HARDWARE_ICONS]. Drawn as a plain bitmap an icon is held twice, in the heap
     * and as a texture: on a 55-app S23 this took 8 MB off the open drawer and off home in the background.
     * Launcher3 does the same.
     */
    private fun hardware(b: android.graphics.Bitmap) =
        if (HARDWARE_ICONS) b.copy(android.graphics.Bitmap.Config.HARDWARE, false) ?: b else b

    private fun baseIcon(a: App): Drawable = iconCache.get(a.key) ?: run {
        val custom = synchronized(customs) { customs.optJSONObject(a.key)?.optString("icon") } ?: ""
        // Icons.get always ends in a flat bitmap. Decoded outside any lock: prefetch runs this on a worker thread
        // while the UI thread may decode the same icon, so a duplicate decode is merged by the put below.
        val dated = dateIcons["${a.pkg}/${a.cls}"]?.takeIf { a.info.user == Process.myUserHandle() }
        val day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)
        // A date icon's disk entry also holds the day it shows, so tomorrow draws afresh.
        val (gen, icons, appCache) = synchronized(this) { Triple(generation, icons, appCache) }
        val d = BitmapDrawable(resources, hardware(appCache.icon(a, if (dated == null) custom else "$custom|day$day") {
            (icons.get(a.pkg, a.cls, custom) { dated?.takeIf { it != 0 }?.let { dateIcon(a, it, day) } ?: a.info.getBadgedIcon(0) } as BitmapDrawable).bitmap
        }))
        if (gen == synchronized(this) { generation }) iconCache.put(a.key, d)
        d
    }

    /** Launcher activities that draw today's date ("<pkg>.dynamic_icons" meta-data: 31 drawables), to their array; 0 for a Samsung live icon.
     *  Volatile and filled on the worker thread ([requestDateIcons]): the UI thread only ever reads the finished map. */
    @Volatile private var dateIcons: Map<String, Int> = emptyMap()
    /** Asked once: the scan is the same until the app list changes. */
    private val dateIconsAsked = java.util.concurrent.atomic.AtomicBoolean(false)
    /** Set by home: the date icons landed, so surfaces showing one of [packages] redraw. */
    var onDateIcons: ((packages: Collection<String>) -> Unit)? = null

    /** Computes [dateIcons] on the worker thread; the UI thread never asks every app for its meta-data. */
    private fun requestDateIcons() {
        if (!dateIconsAsked.compareAndSet(false, true)) return
        slowScan.execute {
            // ponytail: personal profile only (PackageManager sees one user); a work-profile calendar keeps its static icon.
            val m = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PackageManager.GET_META_DATA)
                .mapNotNull { r -> r.activityInfo.let { ai ->
                    // Samsung's "LiveIconSupport" apps (Samsung Calendar) draw the date into their own icon: 0, no array.
                    (ai.metaData?.getInt("${ai.packageName}.dynamic_icons")?.takeIf { it != 0 }
                        ?: 0.takeIf { ai.applicationInfo.metaData?.getBoolean("LiveIconSupport") == true })?.let { "${ai.packageName}/${ai.name}" to it } } }
                .toMap()
            dateIcons = m
            val pkgs = m.keys.map { it.substringBefore('/') }.distinct()
            // Their icons were already decoded without the date: drop them, so the next draw takes the dated one.
            if (pkgs.isNotEmpty()) iconCache.snapshot().keys.filter { it.substringBefore('/') in pkgs }.forEach(iconCache::remove)
            if (pkgs.isNotEmpty()) ui.post { if (generation == 0) onDateIcons?.invoke(pkgs) }
        }
    }

    /** Day [day]'s drawable from [a]'s dynamic-icon [array], as Launcher3 picks it for Google Calendar. */
    private fun dateIcon(a: App, array: Int, day: Int): Drawable? = runCatching {
        val res = packageManager.getResourcesForApplication(a.info.applicationInfo)
        val ids = res.obtainTypedArray(array)
        val id = try { ids.getResourceId(day - 1, 0) } finally { ids.recycle() }
        res.getDrawableForDensity(id, resources.displayMetrics.densityDpi, null)
    }.getOrNull()

    // ---- Worker side of the icons: decodes, greys a paused profile, fills the caches. A bind calls
    // [iconLater] / [iconIfCached] above; the UI thread never comes down here.
    /** Main activity of [pkg] in profile [user], for apps a backup names by package only. */
    fun mainActivity(pkg: String, user: Long): String? {
        val mine = apps.values.filter { it.pkg == pkg && it.serial == user }
        // A package can have several launcher activities (Google: search and voice search); take the one Android launches.
        val launch = packageManager.getLaunchIntentForPackage(pkg)?.component?.className
        return (mine.firstOrNull { it.cls == launch } ?: mine.firstOrNull())?.cls
    }

    /** An app's name by key, or a "shortcut:" action's shortcut name (see actionName). */
    fun appLabel(key: String): String? = shortcutAction(key)?.let { (p, id, u) ->
        pinnedShortcut(Item(0, 0, 0, pkg = p, shortcutId = id, user = u))?.shortLabel?.toString()
    } ?: apps[key]?.let(::label)
    fun shortcutsFor(a: App): List<ShortcutInfo> = runCatching {
        launcherApps.getShortcuts(LauncherApps.ShortcutQuery().setPackage(a.pkg).setActivity(a.info.componentName)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST), a.info.user)
            .orEmpty().sortedBy { it.rank }.take(4) // Launcher3's MAX_SHORTCUTS
    }.getOrDefault(emptyList())

    /** Every app's shortcuts in every profile, for drawer search; none unless Zephyr is the default home (an Android rule). */
    fun allShortcuts(): List<ShortcutInfo> {
        if (!runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)) return emptyList()
        val query = LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
        // A locked profile throws; its shortcuts are left out.
        return launcherApps.profiles.flatMap { u -> runCatching { launcherApps.getShortcuts(query, u).orEmpty() }.getOrDefault(emptyList()) }
    }

    fun pinnedShortcut(item: Item): ShortcutInfo? = runCatching {
        launcherApps.getShortcuts(LauncherApps.ShortcutQuery().setPackage(item.pkg).setShortcutIds(listOf(item.shortcutId))
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED), userOf(item.user))?.firstOrNull()
    }.getOrNull()

    fun shortcutIcon(s: ShortcutInfo): Drawable =
        runCatching { launcherApps.getShortcutIconDrawable(s, resources.displayMetrics.densityDpi) }.getOrNull() ?: packageManager.defaultActivityIcon
}
