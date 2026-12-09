package com.sajeev.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import java.text.Collator
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

class AppItem(
    val key: String,
    val label: String,
    /** The app's own name (label may be a rename). */
    val original: String,
    val info: LauncherActivityInfo,
    val user: UserHandle,
) {
    val cn get() = info.componentName
    val pkg: String get() = info.componentName.packageName
    var icon: Bitmap? = null
    /** Lower-case, accent-free label for search. */
    val norm: String = Repo.normalize(label)
    val initials: String = norm.split(' ', '-', '_', '.').filter { it.isNotEmpty() }.joinToString("") { it.take(1) }
    val letter: Char = label.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.let { if (it.isLetter()) it else '#' } ?: '#'
}

/** Loads launchable apps (incl. work profile) once, keeps icons in memory, refreshes on installs. */
object Repo {
    private lateinit var ctx: Context
    private val la by lazy { ctx.getSystemService(LauncherApps::class.java) }
    private val um by lazy { ctx.getSystemService(UserManager::class.java) }
    private val icons = ConcurrentHashMap<String, Bitmap>()
    private val exec = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val listeners = LinkedHashSet<() -> Unit>()

    var apps: List<AppItem> = emptyList(); private set
    private var byKey: Map<String, AppItem> = emptyMap()
    private var iconPx = 0
    private var styleSig = ""
    /** Bumped when every icon must be redrawn; a redraw still running for an older one stops. */
    @Volatile private var gen = 0

    fun init(c: Context) {
        ctx = c.applicationContext
        iconPx = Ui.dp(ctx, P.iconDp)
        la.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(p: String, u: UserHandle) = reload(p)
            override fun onPackageAdded(p: String, u: UserHandle) = reload(p)
            override fun onPackageChanged(p: String, u: UserHandle) = reload(p)
            override fun onPackagesAvailable(p: Array<out String>, u: UserHandle, r: Boolean) = reload()
            override fun onPackagesUnavailable(p: Array<out String>, u: UserHandle, r: Boolean) = reload()
        }, main)
        reload()
    }

    fun get(key: String) = byKey[key]
    fun listen(l: () -> Unit) { listeners += l }
    fun unlisten(l: () -> Unit) { listeners -= l }
    private fun notifyListeners() = listeners.toList().forEach { it() }

    /** New size or icon style: redraw every icon. */
    fun applyStyle(px: Int, sig: String) {
        if (px == iconPx && sig == styleSig) return
        iconPx = px; styleSig = sig
        gen++
        exec.execute { icons.clear() }   // on the worker, after any older redraw has stopped
        reload()
    }

    /** One app was renamed or got a new icon/shape. */
    fun refreshApp(key: String) { exec.execute { icons.remove(key) }; reload() }

    fun reload(evictPkg: String? = null) {
        exec.execute {
            val myGen = gen
            if (evictPkg != null) icons.keys.removeIf { it.startsWith("$evictPkg/") }
            val list = ArrayList<AppItem>()
            for (u in la.profiles) {
                val serial = um.getSerialNumberForUser(u)
                val acts = try { la.getActivityList(null, u) } catch (e: Exception) { emptyList() }
                for (i in acts) {
                    if (i.componentName.packageName == ctx.packageName) continue
                    val key = "${i.componentName.flattenToString()}#$serial"
                    val orig = i.label.toString().trim()
                    list += AppItem(key, P.nameOverride(key) ?: orig, orig, i, u)
                }
            }
            val coll = Collator.getInstance().apply { strength = Collator.PRIMARY }
            list.sortWith { a, b -> coll.compare(a.label, b.label) }
            // Publish at once with whatever icons are cached, then fill in the rest.
            list.forEach { it.icon = icons[it.key] }
            val missing = list.filter { it.icon == null }
            main.post { publish(list) }
            if (missing.isEmpty()) return@execute
            val px = if (iconPx > 0) iconPx else (54 * ctx.resources.displayMetrics.density).toInt()
            missing.forEachIndexed { n, a ->
                if (myGen != gen) return@execute   // style changed meanwhile: don't cache old-style icons
                icons[a.key] = render(a, px)
                if (n == 15 || n == missing.lastIndex) {   // first screenful quickly, then the rest
                    val snapshot = HashMap(icons)
                    main.post { list.forEach { it.icon = snapshot[it.key] }; if (apps === list) notifyListeners() }
                }
            }
        }
    }

    private fun publish(list: List<AppItem>) {
        apps = list
        byKey = list.associateBy { it.key }
        notifyListeners()
    }

    private fun render(a: AppItem, px: Int): Bitmap =
        try { Icons.render(ctx, a.info, a.key, a.user, px) }
        catch (e: Throwable) {
            val d = runCatching { a.info.getBadgedIcon(0) }.getOrElse { ctx.packageManager.defaultActivityIcon }
            Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { b -> d.setBounds(0, 0, px, px); d.draw(Canvas(b)) }
        }.also { it.prepareToDraw() }

    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    /** Ranked search: prefix > word prefix > initials > contains > package name. */
    fun search(q: String, pool: List<AppItem>): List<AppItem> {
        val n = normalize(q.trim())
        if (n.isEmpty()) return pool
        return pool.mapNotNull { a ->
            val s = when {
                a.norm.startsWith(n) -> 0
                a.norm.split(' ', '-', '.').any { it.startsWith(n) } -> 1
                a.initials.startsWith(n.replace(" ", "")) && n.length > 1 -> 2
                a.norm.contains(n) -> 3
                a.norm.replace(" ", "").contains(n.replace(" ", "")) -> 4
                a.pkg.contains(n) -> 5
                else -> -1
            }
            if (s < 0) null else s to a
        }.sortedBy { it.first }.map { it.second }
    }

    /** Sensible first-run dock: phone, messages, browser, camera. */
    fun defaultDock(): List<String> {
        val pm = ctx.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        )
        val me = android.os.Process.myUserHandle()
        return intents.mapNotNull { i ->
            val pkg = pm.resolveActivity(i, 0)?.activityInfo?.packageName ?: return@mapNotNull null
            apps.firstOrNull { it.pkg == pkg && it.user == me }?.key
        }.distinct()
    }
}
