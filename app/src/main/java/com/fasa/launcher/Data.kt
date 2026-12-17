package com.fasa.launcher

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.Collator
import java.util.Locale
import java.util.UUID
import kotlin.math.min

val AppJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

@Serializable
data class City(val fa: String, val en: String, val lat: Double, val lon: Double, val prov: String = "") {
    val id: String get() = "$lat,$lon"
    fun name(isFa: Boolean) = if (isFa) fa else en
}

val TEHRAN = City("تهران", "Tehran", 35.69, 51.39, "تهران")

@Serializable
data class Settings(
    val theme: Int = 0,                 // 0 system, 1 light, 2 dark
    val dynamic: Boolean = true,        // Material You
    val accent: Long = 0xFF4F7CFFL,
    val style: Int = 0,                 // 0 glass, 1 minimal, 2 gradient
    val iconShape: Int = 2,             // 0 original, 1 circle, 2 squircle, 3 rounded, 4 square
    val iconSize: Int = 56,
    val showLabels: Boolean = true,
    val labelSize: Int = 11,
    val cols: Int = 4,
    val rows: Int = 6,
    val dockCount: Int = 5,
    val lang: Int = 0,                  // 0 system, 1 fa, 2 en
    val calendar: Int = 0,              // 0 both, 1 shamsi, 2 gregorian
    val persianDigits: Boolean = true,
    val use24h: Boolean = true,
    val effects: Boolean = true,
    val effectMode: Int = 0,            // 0 auto, 1 snow, 2 rain, 3 storm, 4 fog, 5 off
    val intensity: Float = 1f,
    val snowOnIcons: Boolean = true,
    val city: City = TEHRAN,
    val savedCities: List<City> = listOf(TEHRAN),
    val celsius: Boolean = true,
    val swipeUp: Int = 1,               // 0 none, 1 drawer, 2 notifications, 3 lock, 4 settings
    val swipeDown: Int = 2,
    val doubleTap: Int = 3,
    val drawerCols: Int = 4,
    val drawerList: Boolean = false,
    val drawerCategories: Boolean = true,
    val hidden: Set<String> = emptySet(),
    val iconPack: String = "",
    val badges: Boolean = true,
    val showSearch: Boolean = true,
    val lockLayout: Boolean = false,
    val scrim: Float = 0.18f,
)

@Serializable
data class HomeItem(
    val id: String = UUID.randomUUID().toString(),
    val type: String,                   // app, folder, widget, weather, clock
    val page: Int = 0,
    val x: Int = 0,
    val y: Int = 0,
    val w: Int = 1,
    val h: Int = 1,
    val key: String = "",
    val name: String = "",
    val keys: List<String> = emptyList(),
    val widgetId: Int = -1,
)

@Serializable
data class HomeLayout(
    val pages: Int = 2,
    val items: List<HomeItem> = emptyList(),
    val dock: List<HomeItem> = emptyList(),
    val dockDone: Boolean = false,
)

@Serializable
data class Backup(val settings: Settings, val layout: HomeLayout)

fun isFa(s: Settings = Store.settings) = s.lang == 1 || (s.lang == 0 && Locale.getDefault().language == "fa")

object Store {
    private var sp: SharedPreferences? = null
    var settings by mutableStateOf(Settings())
        private set
    var layout by mutableStateOf(HomeLayout())
        private set

    fun init(ctx: Context) {
        if (sp != null) return
        val p = ctx.applicationContext.getSharedPreferences("fasa", Context.MODE_PRIVATE)
        sp = p
        settings = p.getString("settings", null)
            ?.let { runCatching { AppJson.decodeFromString<Settings>(it) }.getOrNull() } ?: Settings()
        layout = p.getString("layout", null)
            ?.let { runCatching { AppJson.decodeFromString<HomeLayout>(it) }.getOrNull() }
            ?: HomeLayout(items = listOf(
                HomeItem(type = "clock", x = 0, y = 0, w = 4, h = 1),
                HomeItem(type = "weather", x = 0, y = 1, w = 4, h = 2),
            ))
    }

    private fun save() {
        sp?.edit()
            ?.putString("settings", AppJson.encodeToString(settings))
            ?.putString("layout", AppJson.encodeToString(layout))
            ?.apply()
    }

    fun update(f: (Settings) -> Settings) { settings = f(settings); save() }
    fun edit(f: (HomeLayout) -> HomeLayout) { layout = f(layout); save() }

    fun exportJson(): String = AppJson.encodeToString(Backup(settings, layout))
    fun import(json: String): Boolean = runCatching {
        val b = AppJson.decodeFromString<Backup>(json)
        settings = b.settings
        // widget ids are device specific, so they are not restored
        layout = b.layout.copy(items = b.layout.items.filter { it.type != "widget" })
        save(); true
    }.getOrDefault(false)

    fun resetLayout() {
        layout = HomeLayout(items = listOf(
            HomeItem(type = "clock", x = 0, y = 0, w = 4, h = 1),
            HomeItem(type = "weather", x = 0, y = 1, w = 4, h = 2),
        ))
        save()
        Ops.autoDock()
    }
}

data class AppInfo(val key: String, val pkg: String, val cls: String, val label: String, val category: Int) {
    fun intent(): Intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        .setClassName(pkg, cls)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
}

object AppRepo {
    var apps by mutableStateOf<List<AppInfo>>(emptyList())
        private set
    var map by mutableStateOf<Map<String, AppInfo>>(emptyMap())
        private set

    fun load(ctx: Context) {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val list = pm.queryIntentActivities(i, 0)
        val col = Collator.getInstance(Locale("fa"))
        val out = list.map { r ->
            val ai = r.activityInfo
            AppInfo("${ai.packageName}/${ai.name}", ai.packageName, ai.name, r.loadLabel(pm).toString(), ai.applicationInfo.category)
        }.sortedWith { a, b -> col.compare(a.label, b.label) }
        apps = out
        map = out.associateBy { it.key }
    }

    /** 0 social, 1 media, 2 games, 3 tools, 4 other */
    fun group(c: Int) = when (c) { 4 -> 0; 1, 2, 3 -> 1; 0 -> 2; 5, 6, 7, 8 -> 3; else -> 4 }
}

object Ops {
    fun hit(L: HomeLayout, page: Int, x: Int, y: Int, w: Int, h: Int, ignore: String?): HomeItem? =
        L.items.firstOrNull {
            it.page == page && it.id != ignore && x < it.x + it.w && x + w > it.x && y < it.y + it.h && y + h > it.y
        }

    fun findFree(L: HomeLayout, w: Int, h: Int, cols: Int, rows: Int): Triple<Int, Int, Int>? {
        for (p in 0 until L.pages) for (y in 0..(rows - h)) for (x in 0..(cols - w))
            if (hit(L, p, x, y, w, h, null) == null) return Triple(p, x, y)
        return null
    }

    fun place(item: HomeItem) {
        val s = Store.settings
        Store.edit { L ->
            val f = findFree(L, item.w, item.h, s.cols, s.rows)
            if (f != null) L.copy(items = L.items + item.copy(page = f.first, x = f.second, y = f.third))
            else L.copy(pages = L.pages + 1, items = L.items + item.copy(page = L.pages, x = 0, y = 0))
        }
    }

    fun addApp(key: String) = place(HomeItem(type = "app", key = key))

    fun addWidget(id: Int, w: Int, h: Int) = place(HomeItem(type = "widget", widgetId = id, w = w, h = h))

    fun remove(item: HomeItem) {
        Store.edit { L -> L.copy(items = L.items.filter { it.id != item.id }, dock = L.dock.filter { it.id != item.id }) }
        if (item.type == "widget") runCatching { WidgetHost.host.deleteAppWidgetId(item.widgetId) }
    }

    fun update(item: HomeItem) = Store.edit { L ->
        L.copy(items = L.items.map { if (it.id == item.id) item else it },
            dock = L.dock.map { if (it.id == item.id) item else it })
    }

    fun moveToDock(item: HomeItem) {
        val s = Store.settings
        Store.edit { L ->
            val used = L.dock.map { it.x }.toSet()
            val slot = (0 until s.dockCount).firstOrNull { it !in used } ?: return@edit L
            L.copy(items = L.items.filter { it.id != item.id }, dock = L.dock + item.copy(page = -1, x = slot))
        }
    }

    fun moveToHome(item: HomeItem) {
        val s = Store.settings
        Store.edit { L ->
            val base = L.copy(dock = L.dock.filter { it.id != item.id })
            val f = findFree(base, 1, 1, s.cols, s.rows)
            if (f == null) base.copy(pages = base.pages + 1, items = base.items + item.copy(page = base.pages, x = 0, y = 0))
            else base.copy(items = base.items + item.copy(page = f.first, x = f.second, y = f.third))
        }
    }

    fun merge(target: HomeItem, dragged: HomeItem, name: String) = Store.edit { L ->
        val rest = L.items.filter { it.id != dragged.id && it.id != target.id }
        val folder = if (target.type == "folder") target.copy(keys = target.keys + dragged.key)
        else HomeItem(type = "folder", page = target.page, x = target.x, y = target.y, name = name, keys = listOf(target.key, dragged.key))
        L.copy(items = rest + folder, dock = L.dock.filter { it.id != dragged.id })
    }

    fun removeFromFolder(folder: HomeItem, key: String) {
        Store.edit { L -> L.copy(items = L.items.map { if (it.id == folder.id) it.copy(keys = it.keys - key) else it }) }
        addApp(key)
        cleanup(AppRepo.map.keys)
    }

    fun resize(item: HomeItem, dw: Int, dh: Int): Boolean {
        val s = Store.settings
        val nw = item.w + dw; val nh = item.h + dh
        if (nw < 1 || nh < 1 || item.x + nw > s.cols || item.y + nh > s.rows) return false
        if (hit(Store.layout, item.page, item.x, item.y, nw, nh, item.id) != null) return false
        update(item.copy(w = nw, h = nh)); return true
    }

    fun addPage() = Store.edit { if (it.pages < 8) it.copy(pages = it.pages + 1) else it }

    fun deletePage(p: Int): Boolean {
        val L = Store.layout
        if (L.pages <= 1 || L.items.any { it.page == p }) return false
        Store.edit { l -> l.copy(pages = l.pages - 1, items = l.items.map { if (it.page > p) it.copy(page = it.page - 1) else it }) }
        return true
    }

    /** Drop apps that were uninstalled; collapse folders. Never wipes when the app list is empty. */
    fun cleanup(valid: Set<String>) {
        if (valid.isEmpty()) return
        Store.edit { L ->
            fun ok(i: HomeItem) = i.type != "app" || i.key in valid
            val items = L.items.filter(::ok).mapNotNull { i ->
                if (i.type != "folder") i else {
                    val ks = i.keys.filter { it in valid }
                    when (ks.size) { 0 -> null; 1 -> i.copy(type = "app", key = ks[0], keys = emptyList()); else -> i.copy(keys = ks) }
                }
            }
            L.copy(items = items, dock = L.dock.filter(::ok))
        }
    }

    /** After grid size changes, make sure every item is inside the grid. */
    fun reflow() {
        val s = Store.settings
        Store.edit { L ->
            val bad = L.items.filter { it.x + it.w > s.cols || it.y + it.h > s.rows } +
                L.dock.filter { it.x >= s.dockCount }.map { it.copy(page = 0, x = 0, y = 0) }
            var cur = L.items.filter { it !in bad }
            var pages = L.pages
            bad.forEach { b ->
                val w = min(b.w, s.cols); val h = min(b.h, s.rows)
                val f = findFree(L.copy(items = cur, pages = pages), w, h, s.cols, s.rows)
                cur = if (f != null) cur + b.copy(w = w, h = h, page = f.first, x = f.second, y = f.third)
                else { pages++; cur + b.copy(w = w, h = h, page = pages - 1, x = 0, y = 0) }
            }
            L.copy(items = cur, pages = pages, dock = L.dock.filter { it.x < s.dockCount })
        }
    }

    fun autoDock() {
        val L = Store.layout
        if (L.dockDone || AppRepo.apps.isEmpty()) return
        val pm = UI.app.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )
        val dock = ArrayList<HomeItem>()
        for (i in intents) {
            val pkg = runCatching { pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName }.getOrNull() ?: continue
            if (pkg == "android") continue
            val app = AppRepo.apps.firstOrNull { it.pkg == pkg } ?: continue
            if (dock.none { it.key == app.key }) dock.add(HomeItem(type = "app", key = app.key, page = -1, x = dock.size))
        }
        Store.edit { it.copy(dock = dock, dockDone = true) }
    }
}
