package com.fasa.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

object IconLoader {
    private val cache = HashMap<String, ImageBitmap>()
    private var packName = ""
    private var packRes: Resources? = null
    private var packMap: Map<String, String> = emptyMap()

    @Synchronized
    fun peek(app: AppInfo, shape: Int, pack: String): ImageBitmap? =
        if (pack == packName) cache["${app.key}|$shape"] else null

    @Synchronized
    fun get(ctx: Context, app: AppInfo, shape: Int, pack: String): ImageBitmap {
        if (pack != packName) { loadPack(ctx, pack); cache.clear() }
        val k = "${app.key}|$shape"
        cache[k]?.let { return it }
        val b = render(ctx, app, shape).asImageBitmap()
        cache[k] = b
        return b
    }

    private fun loadPack(ctx: Context, pack: String) {
        packName = pack; packRes = null; packMap = emptyMap()
        if (pack.isEmpty()) return
        try {
            val r = ctx.packageManager.getResourcesForApplication(pack)
            val id = r.getIdentifier("appfilter", "xml", pack)
            val p: XmlPullParser = if (id != 0) r.getXml(id) else {
                val x = XmlPullParserFactory.newInstance().newPullParser()
                x.setInput(r.assets.open("appfilter.xml"), "utf-8"); x
            }
            val m = HashMap<String, String>()
            var e = p.eventType
            while (e != XmlPullParser.END_DOCUMENT) {
                if (e == XmlPullParser.START_TAG && p.name == "item") {
                    val c = p.getAttributeValue(null, "component")
                    val d = p.getAttributeValue(null, "drawable")
                    if (c != null && d != null && c.startsWith("ComponentInfo{"))
                        m[c.removePrefix("ComponentInfo{").removeSuffix("}")] = d
                }
                e = p.next()
            }
            packRes = r; packMap = m
        } catch (_: Throwable) { }
    }

    private fun shapePath(shape: Int, s: Float): Path? {
        val p = Path()
        when (shape) {
            1 -> p.addCircle(s / 2, s / 2, s / 2, Path.Direction.CW)
            2 -> p.addRoundRect(0f, 0f, s, s, s * 0.34f, s * 0.34f, Path.Direction.CW)
            3 -> p.addRoundRect(0f, 0f, s, s, s * 0.18f, s * 0.18f, Path.Direction.CW)
            4 -> p.addRoundRect(0f, 0f, s, s, s * 0.08f, s * 0.08f, Path.Direction.CW)
            else -> return null
        }
        return p
    }

    private fun render(ctx: Context, app: AppInfo, shape: Int): Bitmap {
        val size = 168
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val packD = packRes?.let { r ->
            packMap["${app.pkg}/${app.cls}"]?.let { n ->
                val id = r.getIdentifier(n, "drawable", packName)
                if (id != 0) runCatching { r.getDrawable(id, null) }.getOrNull() else null
            }
        }
        val raw = packD ?: runCatching { ctx.packageManager.getActivityIcon(ComponentName(app.pkg, app.cls)) }
            .getOrElse { ctx.packageManager.defaultActivityIcon }
        val d = (raw.constantState?.newDrawable() ?: raw).mutate()
        val path = shapePath(shape, size.toFloat())
        if (d is AdaptiveIconDrawable && packD == null) {
            if (path == null) {
                d.setBounds(0, 0, size, size); d.draw(c)
            } else {
                c.save(); c.clipPath(path)
                val o = (size * 0.25f).toInt()
                d.background?.let { it.setBounds(-o, -o, size + o, size + o); it.draw(c) }
                d.foreground?.let { it.setBounds(-o, -o, size + o, size + o); it.draw(c) }
                c.restore()
            }
        } else if (path != null && packD == null) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = 0xFFF1F3F6.toInt()
            c.drawPath(path, p)
            c.save(); c.clipPath(path)
            val i = (size * 0.14f).toInt()
            d.setBounds(i, i, size - i, size - i); d.draw(c)
            c.restore()
        } else {
            d.setBounds(0, 0, size, size); d.draw(c)
        }
        return bmp
    }
}

object IconPacks {
    fun list(ctx: Context): List<Pair<String, String>> {
        val pm = ctx.packageManager
        val seen = LinkedHashMap<String, String>()
        for (a in listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.anddoes.launcher.THEME")) {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(Intent(a), 0).forEach { seen[it.activityInfo.packageName] = it.loadLabel(pm).toString() }
        }
        return seen.toList()
    }
}

@Composable
fun AppIcon(app: AppInfo, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current.applicationContext
    val shape = Store.settings.iconShape
    val pack = Store.settings.iconPack
    val img by produceState(IconLoader.peek(app, shape, pack), app.key, shape, pack) {
        value = withContext(Dispatchers.Default) { IconLoader.get(ctx, app, shape, pack) }
    }
    Box(modifier.size(size)) {
        img?.let { Image(it, null, Modifier.fillMaxSize()) }
    }
}
