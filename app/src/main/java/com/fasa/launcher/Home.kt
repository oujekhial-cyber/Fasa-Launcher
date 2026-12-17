@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.fasa.launcher

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

class Host(
    val pickWallpaper: () -> Unit,
    val locate: ((City?) -> Unit) -> Unit,
    val exportBackup: () -> Unit,
    val importBackup: () -> Unit,
    val addWidget: (AppWidgetProviderInfo) -> Unit,
)

object UI {
    lateinit var app: Context
    var drawer by mutableStateOf(false)
    var focusSearch by mutableStateOf(false)
    var settings by mutableStateOf(false)
    var edit by mutableStateOf(false)
    var menu by mutableStateOf<HomeItem?>(null)
    var folder by mutableStateOf<String?>(null)
    var folderApp by mutableStateOf<Pair<String, String>?>(null)
    var rename by mutableStateOf<HomeItem?>(null)
    var homeMenu by mutableStateOf(false)
    var weatherSheet by mutableStateOf(false)
    var cityPicker by mutableStateOf(false)
    var widgetPicker by mutableStateOf(false)

    var dragItem by mutableStateOf<HomeItem?>(null)
    var dragFromDock = false
    var dragPos by mutableStateOf(Offset.Zero)
    var currentPage = 0
    var pagerRect = Rect.Zero
    var dockRect = Rect.Zero
    var removeRect = Rect.Zero
    var infoRect = Rect.Zero

    fun closeAll() {
        drawer = false; settings = false; edit = false; menu = null; folder = null
        homeMenu = false; weatherSheet = false; cityPicker = false; widgetPicker = false
    }

    fun beginDrag(item: HomeItem, fromDock: Boolean, center: Offset) {
        dragFromDock = fromDock
        if (item.type != "app") infoRect = Rect.Zero
        dragPos = center
        dragItem = item
    }

    fun finishDrag(total: Float) {
        val item = dragItem ?: return
        dragItem = null
        if (total < 14f) { menu = item; return }
        val pos = dragPos
        val s = Store.settings
        when {
            removeRect.contains(pos) -> Ops.remove(item)
            infoRect.contains(pos) && item.type == "app" -> runCatching { openAppInfo(app, item.key.substringBefore('/')) }
            dockRect.contains(pos) && (item.type == "app" || item.type == "folder") -> dockDrop(item, pos, s)
            pagerRect.contains(pos) -> gridDrop(item, pos, s)
        }
    }

    private fun dockDrop(item: HomeItem, pos: Offset, s: Settings) {
        val slotW = dockRect.width / s.dockCount
        val idx = ((pos.x - dockRect.left) / slotW).toInt().coerceIn(0, s.dockCount - 1)
        Store.edit { L ->
            val others = L.dock.filter { it.id != item.id }
            val used = others.map { it.x }.toSet()
            val slot = (0 until s.dockCount).filter { it !in used }.minByOrNull { abs(it - idx) } ?: return@edit L
            L.copy(items = L.items.filter { it.id != item.id }, dock = others + item.copy(page = -1, x = slot))
        }
    }

    private fun gridDrop(item: HomeItem, pos: Offset, s: Settings) {
        val pad = 8 * app.resources.displayMetrics.density
        val cw = (pagerRect.width - 2 * pad) / s.cols
        val ch = pagerRect.height / s.rows
        val lx = pos.x - pagerRect.left - pad
        val ly = pos.y - pagerRect.top
        val ux = floor(lx / cw).toInt().coerceIn(0, s.cols - 1)
        val uy = floor(ly / ch).toInt().coerceIn(0, s.rows - 1)
        val tx = ((lx - item.w * cw / 2) / cw).roundToInt().coerceIn(0, maxOf(0, s.cols - item.w))
        val ty = ((ly - item.h * ch / 2) / ch).roundToInt().coerceIn(0, maxOf(0, s.rows - item.h))
        val page = currentPage
        val L = Store.layout
        val under = if (item.w == 1 && item.h == 1) Ops.hit(L, page, ux, uy, 1, 1, item.id) else null
        val folderName = if (isFa()) "پوشه" else "Folder"
        if (under != null && item.type == "app" && (under.type == "app" || under.type == "folder")) {
            Ops.merge(under, item, folderName); return
        }
        if (Ops.hit(L, page, tx, ty, item.w, item.h, item.id) == null) {
            Store.edit { l ->
                l.copy(items = l.items.filter { it.id != item.id } + item.copy(page = page, x = tx, y = ty),
                    dock = l.dock.filter { it.id != item.id })
            }
        }
    }
}

fun runAction(ctx: Context, code: Int) {
    when (code) {
        1 -> UI.drawer = true
        2 -> Actions.expandNotifications(ctx)
        3 -> if (!Actions.lock()) {
            Toast.makeText(ctx, if (isFa()) "برای قفل صفحه سرویس دسترس‌پذیری Fasa را فعال کنید" else "Enable the Fasa accessibility service to lock the screen", Toast.LENGTH_LONG).show()
            ctx.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        4 -> UI.settings = true
    }
}

@Composable
fun Root(host: Host) {
    BackHandler(true) { }
    HomeScreen(host)
    if (UI.settings) SettingsScreen(host)
}

@Composable
fun HomeScreen(host: Host) {
    val ctx = LocalContext.current
    val s = Store.settings
    val density = LocalDensity.current
    val pager = rememberPagerState(pageCount = { Store.layout.pages })
    SideEffect { UI.currentPage = pager.currentPage }

    val weather = WeatherRepo.current
    val sky = effectiveSky(s, weather)
    val fxOn = s.effects && s.effectMode != 5
    val cap = remember { Animatable(0.3f) }
    val wantCap = fxOn && (sky == Sky.SNOW || sky == Sky.RAIN || sky == Sky.DRIZZLE || sky == Sky.THUNDER)
    LaunchedEffect(wantCap) {
        cap.animateTo(if (wantCap) 1f else 0f, tween(if (wantCap) 45_000 else 10_000, easing = LinearEasing))
    }
    val capProvider: () -> Float = remember { { cap.value } }
    val skyForCaps = if (fxOn) sky else Sky.CLEAR

    LaunchedEffect(s.city.id) {
        WeatherRepo.loadCached(ctx, s.city)
        while (true) {
            if (WeatherRepo.stale()) WeatherRepo.refresh(ctx, s.city)
            delay(15 * 60_000L)
        }
    }
    LaunchedEffect(Nav.homeTick) {
        if (Nav.homeTick > 0) { UI.closeAll(); pager.animateScrollToPage(0) }
    }
    LaunchedEffect(AppRepo.apps) {
        if (AppRepo.apps.isNotEmpty()) { Ops.cleanup(AppRepo.map.keys); Ops.autoDock() }
    }
    BackHandler(UI.edit) { UI.edit = false }

    val edgePx = with(density) { 40.dp.toPx() }
    val edge by remember {
        derivedStateOf {
            if (UI.dragItem == null) 0 else when {
                UI.dragPos.x < UI.pagerRect.left + edgePx -> -1
                UI.dragPos.x > UI.pagerRect.right - edgePx -> 1
                else -> 0
            }
        }
    }
    LaunchedEffect(edge) {
        if (edge != 0) while (true) {
            delay(850)
            if (edge > 0) {
                if (pager.currentPage >= Store.layout.pages - 1) { Ops.addPage(); delay(150) }
                if (pager.currentPage < Store.layout.pages - 1) pager.animateScrollToPage(pager.currentPage + 1)
            } else if (pager.currentPage > 0) pager.animateScrollToPage(pager.currentPage - 1)
        }
    }

    CompositionLocalProvider(LocalSky provides skyForCaps, LocalSnow provides capProvider) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = s.scrim)))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                    Box(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { UI.pagerRect = it.boundsInRoot() }) {
                        HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 7) { page -> GridPage(page) }
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.Center) {
                        repeat(Store.layout.pages) { i ->
                            Box(Modifier.padding(3.dp).size(if (i == pager.currentPage) 8.dp else 6.dp).clip(CircleShape)
                                .background(Color.White.copy(alpha = if (i == pager.currentPage) 0.95f else 0.4f)))
                        }
                    }
                    if (s.showSearch) SearchPill()
                    Dock()
                }
            }
            if (fxOn) WeatherEffects(sky, s.intensity, weather?.day == false && s.effectMode == 0)
            DragOverlay()
            Drawer()
            ItemMenu()
            HomeMenu(host, pager.currentPage)
            FolderDialog()
            FolderAppMenu()
            UI.rename?.let { r ->
                TextPrompt(t("نام پوشه", "Folder name"), r.name, { n -> if (n.isNotEmpty()) Ops.update(r.copy(name = n)) }, { UI.rename = null })
            }
            if (UI.weatherSheet) WeatherSheet()
            if (UI.cityPicker) CityPicker(host)
            if (UI.widgetPicker) WidgetPicker(host)
        }
    }
}

@Composable
fun GridPage(page: Int) {
    val ctx = LocalContext.current
    val s = Store.settings
    val items = Store.layout.items.filter { it.page == page }
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(horizontal = 8.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { runAction(ctx, Store.settings.doubleTap) },
                    onLongPress = { UI.homeMenu = true },
                    onTap = { UI.edit = false },
                )
            }
            .pointerInput(Unit) {
                var acc = 0f
                detectVerticalDragGestures(
                    onDragStart = { acc = 0f },
                    onDragEnd = {
                        if (acc < -140f) runAction(ctx, Store.settings.swipeUp)
                        else if (acc > 140f) runAction(ctx, Store.settings.swipeDown)
                    },
                    onDragCancel = { acc = 0f },
                ) { _, dy -> acc += dy }
            },
    ) {
        val cw = maxWidth / s.cols
        val ch = maxHeight / s.rows
        items.forEach { item ->
            key(item.id) {
                ItemBox(item, cw, ch, Modifier.offset(cw * item.x, ch * item.y).size(cw * item.w, ch * item.h))
            }
        }
    }
}

@Composable
fun Modifier.dragSource(item: HomeItem, fromDock: Boolean, onClick: () -> Unit): Modifier {
    val haptic = LocalHapticFeedback.current
    val ref = remember { arrayOf(Offset.Zero, Offset.Zero) }
    val click by rememberUpdatedState(onClick)
    val locked = Store.settings.lockLayout
    return this
        .onGloballyPositioned {
            ref[0] = it.positionInRoot()
            ref[1] = Offset(it.size.width.toFloat(), it.size.height.toFloat())
        }
        .pointerInput(item.id, locked) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val lp = awaitLongPressOrCancellation(down.id)
                if (lp == null) {
                    val up = currentEvent.changes.firstOrNull { it.id == down.id }
                    if (up != null && !up.pressed && !up.isConsumed) click()
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (locked) {
                        UI.menu = item
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    UI.beginDrag(item, fromDock, ref[0] + ref[1] / 2f)
                    var total = 0f
                    drag(lp.id) { ch ->
                        val d = ch.positionChange()
                        total += d.getDistance()
                        UI.dragPos += d
                        ch.consume()
                    }
                    UI.finishDrag(total)
                }
            }
        }
}

@Composable
fun ItemBox(item: HomeItem, cw: Dp, ch: Dp, modifier: Modifier) {
    val ctx = LocalContext.current
    val m = modifier.alpha(if (UI.dragItem?.id == item.id) 0f else 1f)
    when (item.type) {
        "app" -> AppRepo.map[item.key]?.let { app -> AppCell(app, m.dragSource(item, false) { launchApp(ctx, app) }) }
        "folder" -> FolderCell(item, m.dragSource(item, false) { UI.folder = item.id })
        "weather" -> WeatherCard(item, m.dragSource(item, false) { UI.weatherSheet = true })
        "clock" -> ClockCard(m.dragSource(item, false) {
            runCatching { ctx.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        })
        "widget" -> WidgetBox(item, cw * item.w, ch * item.h, m)
    }
}

@Composable
fun WidgetBox(item: HomeItem, w: Dp, h: Dp, modifier: Modifier) {
    val info = remember(item.widgetId) { runCatching { WidgetHost.mgr.getAppWidgetInfo(item.widgetId) }.getOrNull() }
    val shape = RoundedCornerShape(22.dp)
    Box(modifier.padding(3.dp).clip(shape)) {
        if (info != null) {
            AndroidView(
                factory = { c -> WidgetHost.host.createView(c, item.widgetId, info) },
                modifier = Modifier.fillMaxSize(),
                update = { v -> v.updateAppWidgetSize(null, w.value.toInt(), h.value.toInt(), w.value.toInt(), h.value.toInt()) },
            )
        } else {
            Text(t("ویجت در دسترس نیست", "Widget unavailable"), color = Color.White, modifier = Modifier.align(Alignment.Center))
        }
        if (UI.edit) Box(Modifier.fillMaxSize().border(2.dp, MaterialTheme.colorScheme.primary, shape).dragSource(item, false) { UI.menu = item })
    }
}

@Composable
fun ClockCard(modifier: Modifier) {
    val s = Store.settings
    val fa = LocalFa.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = LocalDateTime.now(); delay(10_000) } }
    val time = now.format(DateTimeFormatter.ofPattern(if (s.use24h) "HH:mm" else "h:mm"))
    val date = now.toLocalDate()
    val sh = TextStyle(shadow = LabelShadow)
    Dir {
        Column(modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.Center) {
            Text(digits(time), color = Color.White, fontSize = 54.sp, fontWeight = FontWeight.Light, style = sh)
            if (s.calendar != 2) Text(digits(Cal.shamsi(date, fa)), color = Color.White, fontSize = 15.sp, style = sh)
            if (s.calendar != 1) Text(digits(Cal.gregorian(date, fa)), color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, style = sh)
        }
    }
}

@Composable
fun SearchPill() {
    val s = Store.settings
    val sky = LocalSky.current
    val lvl = LocalSnow.current
    Dir {
        CompositionLocalProvider(LocalContentColor provides panelFg()) {
            Row(
                Modifier.padding(horizontal = 24.dp, vertical = 4.dp).fillMaxWidth().height(44.dp)
                    .weatherCap(sky, lvl, 22.dp, s.snowOnIcons).panel(CircleShape)
                    .clip(CircleShape).clickable { UI.focusSearch = true; UI.drawer = true }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null)
                Spacer(Modifier.width(8.dp))
                Text(t("جستجو در برنامه‌ها…", "Search apps…"), color = panelFg().copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
fun Dock() {
    val s = Store.settings
    val L = Store.layout
    val ctx = LocalContext.current
    val sky = LocalSky.current
    val lvl = LocalSnow.current
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            .onGloballyPositioned { UI.dockRect = it.boundsInRoot() }
            .weatherCap(sky, lvl, 30.dp, s.snowOnIcons).panel(RoundedCornerShape(30.dp)),
    ) {
        Row(Modifier.fillMaxWidth().height(s.iconSize.dp + 24.dp), verticalAlignment = Alignment.CenterVertically) {
            for (slot in 0 until s.dockCount) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    val d = L.dock.firstOrNull { it.x == slot }
                    if (d != null) key(d.id) {
                        val m = Modifier.alpha(if (UI.dragItem?.id == d.id) 0f else 1f)
                        when (d.type) {
                            "app" -> AppRepo.map[d.key]?.let { app -> AppCell(app, m.dragSource(d, true) { launchApp(ctx, app) }, label = false) }
                            "folder" -> FolderCell(d, m.dragSource(d, true) { UI.folder = d.id }, label = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DropZone(label: String, remove: Boolean, modifier: Modifier) {
    val hot = (if (remove) UI.removeRect else UI.infoRect).contains(UI.dragPos)
    val color = if (hot) (if (remove) Color(0xCCE53935) else Color(0xCC1E88E5)) else Color.Black.copy(alpha = 0.45f)
    Box(
        modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(color)
            .onGloballyPositioned { if (remove) UI.removeRect = it.boundsInRoot() else UI.infoRect = it.boundsInRoot() },
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White) }
}

@Composable
fun DragOverlay() {
    val item = UI.dragItem ?: return
    val s = Store.settings
    val d = LocalDensity.current
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DropZone(t("حذف", "Remove"), true, Modifier.weight(1f))
        if (item.type == "app") DropZone(t("اطلاعات برنامه", "App info"), false, Modifier.weight(1f))
    }
    val padPx = with(d) { 8.dp.toPx() }
    val wPx = (UI.pagerRect.width - 2 * padPx) / s.cols * item.w
    val hPx = UI.pagerRect.height / s.rows * item.h
    Box(
        Modifier.offset { IntOffset((UI.dragPos.x - wPx / 2).roundToInt(), (UI.dragPos.y - hPx / 2).roundToInt()) }
            .size(with(d) { wPx.toDp() }, with(d) { hPx.toDp() })
            .graphicsLayer { scaleX = 1.1f; scaleY = 1.1f; alpha = 0.95f },
    ) {
        when (item.type) {
            "app" -> AppRepo.map[item.key]?.let { AppCell(it, Modifier.fillMaxSize()) }
            "folder" -> FolderCell(item, Modifier.fillMaxSize())
            else -> Box(Modifier.fillMaxSize().padding(4.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.3f)))
        }
    }
}

@Composable
fun ItemMenu() {
    val item = UI.menu ?: return
    val ctx = LocalContext.current
    val inDock = Store.layout.dock.any { it.id == item.id }
    val acts = mutableListOf<Pair<String, () -> Unit>>()
    var title = ""
    when (item.type) {
        "app" -> {
            val app = AppRepo.map[item.key]
            title = app?.label ?: ""
            acts.act(t("اطلاعات برنامه", "App info")) { runCatching { openAppInfo(ctx, item.key.substringBefore('/')) } }
            acts.act(t("حذف برنامه", "Uninstall")) { runCatching { uninstallApp(ctx, item.key.substringBefore('/')) } }
            if (inDock) acts.act(t("انتقال به صفحه اصلی", "Move to home")) { Ops.moveToHome(item) }
            else acts.act(t("انتقال به داک", "Move to dock")) { Ops.moveToDock(item) }
            acts.act(t("پنهان کردن برنامه", "Hide app")) { Store.update { it.copy(hidden = it.hidden + item.key) }; Ops.remove(item) }
            acts.act(t("حذف از صفحه", "Remove from home")) { Ops.remove(item) }
        }
        "folder" -> {
            title = item.name
            acts.act(t("باز کردن", "Open")) { UI.folder = item.id }
            acts.act(t("تغییر نام", "Rename")) { UI.rename = item }
            if (inDock) acts.act(t("انتقال به صفحه اصلی", "Move to home")) { Ops.moveToHome(item) }
            else acts.act(t("انتقال به داک", "Move to dock")) { Ops.moveToDock(item) }
            acts.act(t("باز کردن پوشه و پخش برنامه‌ها", "Dissolve folder")) {
                item.keys.forEach { Ops.addApp(it) }; Ops.remove(item)
            }
        }
        "weather" -> {
            title = t("کارت آب‌وهوا", "Weather card")
            acts.act(t("انتخاب شهر", "Change city")) { UI.cityPicker = true }
            acts.act(t("جزئیات", "Details")) { UI.weatherSheet = true }
            acts.act(t("بلندتر", "Taller")) { Ops.resize(item, 0, 1) }
            acts.act(t("کوتاه‌تر", "Shorter")) { Ops.resize(item, 0, -1) }
            acts.act(t("حذف", "Remove")) { Ops.remove(item) }
        }
        "clock" -> {
            title = t("ساعت و تاریخ", "Clock & date")
            acts.act(t("حذف", "Remove")) { Ops.remove(item) }
        }
        "widget" -> {
            title = t("ویجت", "Widget")
            acts.act(t("عریض‌تر", "Wider")) { Ops.resize(item, 1, 0) }
            acts.act(t("باریک‌تر", "Narrower")) { Ops.resize(item, -1, 0) }
            acts.act(t("بلندتر", "Taller")) { Ops.resize(item, 0, 1) }
            acts.act(t("کوتاه‌تر", "Shorter")) { Ops.resize(item, 0, -1) }
            acts.act(t("حذف", "Remove")) { Ops.remove(item) }
        }
    }
    ActionSheet(title, acts) { UI.menu = null }
}

@Composable
fun HomeMenu(host: Host, page: Int) {
    if (!UI.homeMenu) return
    val L = Store.layout
    val acts = mutableListOf<Pair<String, () -> Unit>>()
    acts.act(t("ویرایش چیدمان", "Edit layout")) { UI.edit = true }
    acts.act(t("افزودن ویجت", "Add widget")) { UI.widgetPicker = true }
    if (L.items.none { it.type == "weather" }) acts.act(t("افزودن کارت آب‌وهوا", "Add weather card")) { Ops.place(HomeItem(type = "weather", w = 4, h = 2)) }
    if (L.items.none { it.type == "clock" }) acts.act(t("افزودن ساعت و تاریخ", "Add clock & date")) { Ops.place(HomeItem(type = "clock", w = 4, h = 1)) }
    acts.act(t("تغییر تصویر زمینه", "Wallpaper")) { host.pickWallpaper() }
    acts.act(t("افزودن صفحه", "Add page")) { Ops.addPage() }
    acts.act(t("حذف این صفحه (اگر خالی است)", "Delete this page (if empty)")) { Ops.deletePage(page) }
    acts.act(t("تنظیمات", "Settings")) { UI.settings = true }
    ActionSheet("Fasa Launcher", acts) { UI.homeMenu = false }
}

@Composable
fun FolderDialog() {
    val id = UI.folder ?: return
    val f = Store.layout.items.firstOrNull { it.id == id } ?: Store.layout.dock.firstOrNull { it.id == id } ?: return
    val ctx = LocalContext.current
    Dialog(onDismissRequest = { UI.folder = null }) {
        Column(Modifier.clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)).padding(16.dp)) {
            Text(f.name, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.clickable { UI.rename = f }.padding(8.dp))
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.heightIn(max = 340.dp)) {
                items(f.keys) { k ->
                    val app = AppRepo.map[k]
                    if (app != null) Column(
                        Modifier.combinedClickable(
                            onClick = { UI.folder = null; launchApp(ctx, app) },
                            onLongClick = { UI.folderApp = f.id to k },
                        ).padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AppIcon(app, 48.dp)
                        Text(app.label, fontSize = 11.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
fun FolderAppMenu() {
    val (fid, key) = UI.folderApp ?: return
    val ctx = LocalContext.current
    val f = Store.layout.items.firstOrNull { it.id == fid } ?: run { UI.folderApp = null; return }
    val acts = mutableListOf<Pair<String, () -> Unit>>()
    acts.act(t("خارج کردن از پوشه", "Remove from folder")) { UI.folder = null; Ops.removeFromFolder(f, key) }
    acts.act(t("اطلاعات برنامه", "App info")) { runCatching { openAppInfo(ctx, key.substringBefore('/')) } }
    ActionSheet(AppRepo.map[key]?.label ?: "", acts) { UI.folderApp = null }
}

@Composable
fun WidgetPicker(host: Host) {
    val ctx = LocalContext.current
    val pm = ctx.packageManager
    val list = remember {
        WidgetHost.mgr.installedProviders.sortedBy {
            runCatching { pm.getApplicationLabel(pm.getApplicationInfo(it.provider.packageName, 0)).toString() }.getOrDefault("")
        }
    }
    Dialog(onDismissRequest = { UI.widgetPicker = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding()) {
                Text(t("افزودن ویجت", "Add widget"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
                LazyColumn(Modifier.weight(1f)) {
                    items(list) { info ->
                        val appLabel = remember(info) {
                            runCatching { pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString() }.getOrDefault("")
                        }
                        val preview by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, info) {
                            value = withContext(Dispatchers.Default) {
                                runCatching { info.loadPreviewImage(ctx, 0)?.toBitmap(200, 200)?.asImageBitmap() }.getOrNull()
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().clickable { UI.widgetPicker = false; host.addWidget(info) }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(72.dp)) { preview?.let { Image(it, null, Modifier.fillMaxSize()) } }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(info.loadLabel(pm), style = MaterialTheme.typography.bodyLarge)
                                Text(appLabel, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                TextButton({ UI.widgetPicker = false }, Modifier.padding(8.dp)) { Text(t("بستن", "Close")) }
            }
        }
    }
}
