@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.fasa.launcher

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.core.app.NotificationManagerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp))
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, sub: String? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange)
    }
}

@Composable
private fun ChoiceRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, o -> FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(o) }) }
        }
    }
}

@Composable
private fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, label: String, onChange: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row { Text(title, Modifier.weight(1f)); Text(label) }
        Slider(value, onChange, valueRange = range, steps = steps)
    }
}

@Composable
private fun ButtonRow(title: String, sub: String? = null, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title)
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SettingsScreen(host: Host) {
    BackHandler { UI.settings = false }
    val s = Store.settings
    val ctx = LocalContext.current
    val fa = LocalFa.current
    val packs = remember { IconPacks.list(ctx) }
    val notifOn = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    val actions = listOf(t("هیچ", "None"), t("کشوی برنامه", "App drawer"), t("اعلان‌ها", "Notifications"), t("قفل صفحه", "Lock screen"), t("تنظیمات", "Settings"))
    var confirmReset by remember { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            TopAppBar(
                title = { Text(t("تنظیمات Fasa", "Fasa settings")) },
                navigationIcon = { IconButton({ UI.settings = false }) { Icon(Icons.Default.Close, null) } },
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
                item {
                    SectionTitle(t("ظاهر", "Appearance"))
                    ChoiceRow(t("تم", "Theme"), listOf(t("سیستم", "System"), t("روشن", "Light"), t("تاریک", "Dark")), s.theme) { v -> Store.update { it.copy(theme = v) } }
                    SwitchRow(t("رنگ پویا (Material You)", "Dynamic color (Material You)"), s.dynamic) { v -> Store.update { it.copy(dynamic = v) } }
                    if (!s.dynamic) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(0xFF4F7CFFL, 0xFF7C4DFFL, 0xFFE91E63L, 0xFFFF7043L, 0xFFFFB300L, 0xFF26A69AL, 0xFF43A047L, 0xFF00ACC1L).forEach { c ->
                                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c.toInt()))
                                    .border(if (s.accent == c) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    .clickable { Store.update { it.copy(accent = c) } })
                            }
                        }
                    }
                    ChoiceRow(t("سبک پنل‌ها", "Panel style"), listOf(t("شیشه‌ای", "Glass"), t("مینیمال", "Minimal"), t("گرادیان", "Gradient")), s.style) { v -> Store.update { it.copy(style = v) } }
                    ChoiceRow(t("زبان", "Language"), listOf(t("سیستم", "System"), "فارسی", "English"), s.lang) { v -> Store.update { it.copy(lang = v) } }
                    SliderRow(t("تیرگی پس‌زمینه", "Background dim"), s.scrim, 0f..0.6f, 11, "${(s.scrim * 100).roundToInt()}%") { v -> Store.update { it.copy(scrim = v) } }
                    ButtonRow(t("تغییر تصویر زمینه", "Change wallpaper")) { host.pickWallpaper() }

                    SectionTitle(t("صفحه اصلی", "Home screen"))
                    SliderRow(t("ستون‌ها", "Columns"), s.cols.toFloat(), 3f..6f, 2, "${s.cols}") { v -> Store.update { it.copy(cols = v.roundToInt()) }; Ops.reflow() }
                    SliderRow(t("ردیف‌ها", "Rows"), s.rows.toFloat(), 4f..8f, 3, "${s.rows}") { v -> Store.update { it.copy(rows = v.roundToInt()) }; Ops.reflow() }
                    SliderRow(t("تعداد آیکون داک", "Dock icons"), s.dockCount.toFloat(), 3f..6f, 2, "${s.dockCount}") { v -> Store.update { it.copy(dockCount = v.roundToInt()) }; Ops.reflow() }
                    SwitchRow(t("نوار جستجو", "Search bar"), s.showSearch) { v -> Store.update { it.copy(showSearch = v) } }
                    SwitchRow(t("قفل کردن چیدمان", "Lock layout"), s.lockLayout, t("جلوگیری از جابه‌جایی تصادفی", "Prevent accidental moves")) { v -> Store.update { it.copy(lockLayout = v) } }

                    SectionTitle(t("آیکون‌ها", "Icons"))
                    ChoiceRow(t("شکل آیکون", "Icon shape"), listOf(t("اصلی", "Original"), t("دایره", "Circle"), t("اسکوئیرکل", "Squircle"), t("گوشه‌گرد", "Rounded"), t("مربع", "Square")), s.iconShape) { v -> Store.update { it.copy(iconShape = v) } }
                    SliderRow(t("اندازه آیکون", "Icon size"), s.iconSize.toFloat(), 44f..72f, 6, "${s.iconSize}dp") { v -> Store.update { it.copy(iconSize = v.roundToInt()) } }
                    SwitchRow(t("نمایش نام برنامه", "Show labels"), s.showLabels) { v -> Store.update { it.copy(showLabels = v) } }
                    SliderRow(t("اندازه نام", "Label size"), s.labelSize.toFloat(), 9f..14f, 4, "${s.labelSize}sp") { v -> Store.update { it.copy(labelSize = v.roundToInt()) } }
                    SwitchRow(t("نشان اعلان روی آیکون", "Notification badges"), s.badges,
                        if (notifOn) null else t("نیاز به دسترسی اعلان‌ها", "Needs notification access")) { v -> Store.update { it.copy(badges = v) } }
                    if (!notifOn) ButtonRow(t("فعال‌سازی دسترسی اعلان‌ها", "Grant notification access")) {
                        ctx.startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    val packNames = listOf(t("پیش‌فرض", "Default")) + packs.map { it.second }
                    val sel = if (s.iconPack.isEmpty()) 0 else (packs.indexOfFirst { it.first == s.iconPack } + 1).coerceAtLeast(0)
                    ChoiceRow(t("آیکون‌پک", "Icon pack"), packNames, sel) { i -> Store.update { it.copy(iconPack = if (i == 0) "" else packs[i - 1].first) } }

                    SectionTitle(t("کشوی برنامه‌ها", "App drawer"))
                    SliderRow(t("ستون‌ها", "Columns"), s.drawerCols.toFloat(), 3f..6f, 2, "${s.drawerCols}") { v -> Store.update { it.copy(drawerCols = v.roundToInt()) } }
                    SwitchRow(t("نمایش لیستی", "List view"), s.drawerList) { v -> Store.update { it.copy(drawerList = v) } }
                    SwitchRow(t("دسته‌بندی خودکار", "Auto categories"), s.drawerCategories) { v -> Store.update { it.copy(drawerCategories = v) } }
                    s.hidden.forEach { k ->
                        val a = AppRepo.map[k]
                        if (a != null) ButtonRow(t("نمایش دوباره: ", "Unhide: ") + a.label) { Store.update { it.copy(hidden = it.hidden - k) } }
                    }

                    SectionTitle(t("آب‌وهوا و افکت‌ها", "Weather & effects"))
                    ButtonRow(t("شهر آب‌وهوا", "Weather city"), s.city.name(fa)) { UI.cityPicker = true }
                    SwitchRow(t("افکت آب‌وهوا روی صفحه", "Weather effects on screen"), s.effects) { v -> Store.update { it.copy(effects = v) } }
                    ChoiceRow(t("حالت افکت", "Effect mode"), listOf(t("خودکار (طبق هوا)", "Auto (by weather)"), t("برف", "Snow"), t("باران", "Rain"), t("طوفان", "Storm"), t("مه", "Fog"), t("خاموش", "Off")), s.effectMode) { v -> Store.update { it.copy(effectMode = v) } }
                    SliderRow(t("شدت افکت", "Intensity"), s.intensity, 0.3f..2f, 16, "${(s.intensity * 100).roundToInt()}%") { v -> Store.update { it.copy(intensity = v) } }
                    SwitchRow(t("نشستن برف/باران روی آیکون‌ها", "Snow/rain settling on icons"), s.snowOnIcons) { v -> Store.update { it.copy(snowOnIcons = v) } }
                    SwitchRow(t("دما به سانتی‌گراد", "Celsius"), s.celsius) { v -> Store.update { it.copy(celsius = v) } }

                    SectionTitle(t("تقویم و ساعت", "Calendar & clock"))
                    ChoiceRow(t("نوع تاریخ", "Date type"), listOf(t("هر دو", "Both"), t("شمسی", "Shamsi"), t("میلادی", "Gregorian")), s.calendar) { v -> Store.update { it.copy(calendar = v) } }
                    SwitchRow(t("ارقام فارسی", "Persian digits"), s.persianDigits) { v -> Store.update { it.copy(persianDigits = v) } }
                    SwitchRow(t("ساعت ۲۴ ساعته", "24-hour clock"), s.use24h) { v -> Store.update { it.copy(use24h = v) } }

                    SectionTitle(t("ژست‌ها", "Gestures"))
                    ChoiceRow(t("کشیدن به بالا", "Swipe up"), actions, s.swipeUp) { v -> Store.update { it.copy(swipeUp = v) } }
                    ChoiceRow(t("کشیدن به پایین", "Swipe down"), actions, s.swipeDown) { v -> Store.update { it.copy(swipeDown = v) } }
                    ChoiceRow(t("دوبار لمس", "Double tap"), actions, s.doubleTap) { v -> Store.update { it.copy(doubleTap = v) } }
                    ButtonRow(t("فعال‌سازی سرویس دسترس‌پذیری (برای قفل صفحه)", "Enable accessibility service (for lock screen)"),
                        if (GestureService.instance != null) t("فعال است", "Enabled") else t("غیرفعال", "Disabled")) {
                        ctx.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }

                    SectionTitle(t("سیستم و پشتیبان", "System & backup"))
                    ButtonRow(t("انتخاب Fasa به عنوان لانچر پیش‌فرض", "Set Fasa as default launcher")) {
                        ctx.startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    ButtonRow(t("ذخیره پشتیبان", "Export backup")) { host.exportBackup() }
                    ButtonRow(t("بازگردانی پشتیبان", "Import backup")) { host.importBackup() }
                    ButtonRow(t("بازنشانی چیدمان", "Reset layout")) { confirmReset = true }
                    ButtonRow("Fasa Launcher 1.0.0", t("ساخته شده با Kotlin و Jetpack Compose. داده‌ی آب‌وهوا: Open-Meteo", "Built with Kotlin & Jetpack Compose. Weather data: Open-Meteo")) {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://open-meteo.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }
        }
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text(t("بازنشانی چیدمان؟", "Reset layout?")) },
        text = { Text(t("همه‌ی آیکون‌ها و ویجت‌های صفحه اصلی پاک می‌شوند.", "All home screen icons and widgets will be removed.")) },
        confirmButton = { TextButton({ Store.resetLayout(); confirmReset = false }) { Text(t("بازنشانی", "Reset")) } },
        dismissButton = { TextButton({ confirmReset = false }) { Text(t("لغو", "Cancel")) } },
    )
}
