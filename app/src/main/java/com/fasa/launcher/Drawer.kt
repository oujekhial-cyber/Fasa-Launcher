@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.fasa.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun Drawer() {
    AnimatedVisibility(
        UI.drawer,
        enter = slideInVertically(tween(300)) { it / 4 } + fadeIn(tween(220)),
        exit = slideOutVertically(tween(220)) { it / 4 } + fadeOut(tween(180)),
    ) { DrawerBody() }
}

@Composable
private fun DrawerApp(app: AppInfo, list: Boolean, onClick: () -> Unit, onLong: () -> Unit) {
    val s = Store.settings
    val sky = LocalSky.current
    val lvl = LocalSnow.current
    val sz = s.iconSize.dp
    val m = Modifier.combinedClickable(onClick = onClick, onLongClick = onLong)
    val icon: @Composable () -> Unit = {
        Box(Modifier.weatherCap(sky, lvl, shapeCorner(s.iconShape, sz), s.snowOnIcons)) {
            AppIcon(app, sz)
            BadgeDot(app.pkg, Modifier.align(Alignment.TopEnd))
        }
    }
    if (list) {
        Row(m.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            icon(); Spacer(Modifier.width(16.dp))
            Text(app.label, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
        }
    } else {
        Column(m.padding(vertical = 8.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            icon()
            if (s.showLabels) Text(app.label, color = MaterialTheme.colorScheme.onSurface, fontSize = s.labelSize.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun DrawerBody() {
    val ctx = LocalContext.current
    val s = Store.settings
    var q by remember { mutableStateOf("") }
    var cat by remember { mutableIntStateOf(-1) }
    var menuApp by remember { mutableStateOf<AppInfo?>(null) }
    val fr = remember { FocusRequester() }
    BackHandler { if (q.isNotEmpty()) q = "" else UI.drawer = false }
    LaunchedEffect(Unit) {
        if (UI.focusSearch) { UI.focusSearch = false; delay(250); runCatching { fr.requestFocus() } }
    }
    val apps = AppRepo.apps
    val list = remember(apps, q, cat, s.hidden) {
        val k = q.trim()
        apps.filter { it.key !in s.hidden }
            .filter { k.isEmpty() || it.label.contains(k, true) || it.pkg.contains(k, true) }
            .filter { k.isNotEmpty() || cat == -1 || AppRepo.group(it.category) == cat }
    }
    fun open(a: AppInfo) { UI.drawer = false; launchApp(ctx, a) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = if (s.style == 0) 0.84f else 0.96f))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            var acc by remember { mutableFloatStateOf(0f) }
            Box(
                Modifier.fillMaxWidth().height(28.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(onDragStart = { acc = 0f }, onDragEnd = { if (acc > 80f) UI.drawer = false }) { _, dy -> acc += dy }
                },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(40.dp).height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)))
            }
            TextField(
                q, { q = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(fr),
                placeholder = { Text(t("جستجو در برنامه‌ها", "Search apps")) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = { if (q.isNotEmpty()) IconButton({ q = "" }) { Icon(Icons.Default.Close, null) } },
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { list.firstOrNull()?.let { open(it) } }),
            )
            if (s.drawerCategories && q.isBlank()) {
                val names = listOf(t("همه", "All"), t("اجتماعی", "Social"), t("رسانه", "Media"), t("بازی", "Games"), t("ابزار", "Tools"), t("سایر", "Other"))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(names.size) { i ->
                        FilterChip(selected = cat == i - 1, onClick = { cat = i - 1 }, label = { Text(names[i]) })
                    }
                }
            }
            if (s.drawerList) {
                LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(list, key = { it.key }) { a -> DrawerApp(a, true, { open(a) }, { menuApp = a }) }
                }
            } else {
                LazyVerticalGrid(GridCells.Fixed(s.drawerCols), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                    items(list, key = { it.key }) { a -> DrawerApp(a, false, { open(a) }, { menuApp = a }) }
                }
            }
        }
    }

    menuApp?.let { a ->
        val acts = mutableListOf<Pair<String, () -> Unit>>()
        acts.act(t("افزودن به صفحه اصلی", "Add to home")) { UI.drawer = false; Ops.addApp(a.key) }
        acts.act(t("افزودن به داک", "Add to dock")) {
            Ops.moveToDock(HomeItem(type = "app", key = a.key))
        }
        acts.act(t("اطلاعات برنامه", "App info")) { runCatching { openAppInfo(ctx, a.pkg) } }
        acts.act(t("حذف برنامه", "Uninstall")) { runCatching { uninstallApp(ctx, a.pkg) } }
        acts.act(t("پنهان کردن", "Hide")) { Store.update { it.copy(hidden = it.hidden + a.key) } }
        ActionSheet(a.label, acts) { menuApp = null }
    }
}
