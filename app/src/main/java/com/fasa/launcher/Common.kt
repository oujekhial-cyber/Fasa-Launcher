@file:OptIn(ExperimentalMaterial3Api::class)

package com.fasa.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalFa = compositionLocalOf { false }

@Composable fun t(fa: String, en: String) = if (LocalFa.current) fa else en
@Composable fun digits(s: String): String = Cal.digits(s, Store.settings.persianDigits && LocalFa.current)

@Composable
fun Dir(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalLayoutDirection provides if (LocalFa.current) LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = content,
    )
}

@Composable
fun FasaTheme(content: @Composable () -> Unit) {
    val s = Store.settings
    val ctx = LocalContext.current
    val dark = when (s.theme) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val accent = Color(s.accent.toInt())
    val scheme = when {
        s.dynamic && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme(primary = accent)
        else -> lightColorScheme(primary = accent)
    }
    val fa = isFa(s)
    CompositionLocalProvider(
        LocalFa provides fa,
        LocalLayoutDirection provides if (fa) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) { MaterialTheme(colorScheme = scheme, content = content) }
}

@Composable
fun panelFg(): Color = if (Store.settings.style == 1) MaterialTheme.colorScheme.onSurface else Color.White

@Composable
fun Modifier.panel(shape: Shape): Modifier {
    val c = MaterialTheme.colorScheme
    return when (Store.settings.style) {
        0 -> this.background(Color.Black.copy(alpha = 0.30f), shape).border(1.dp, Color.White.copy(alpha = 0.22f), shape)
        1 -> this.background(c.surface.copy(alpha = 0.92f), shape)
        else -> this.background(Brush.linearGradient(listOf(c.primary.copy(alpha = 0.85f), c.tertiary.copy(alpha = 0.75f))), shape)
    }
}

val LabelShadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 2f), 6f)

fun MutableList<Pair<String, () -> Unit>>.act(label: String, f: () -> Unit) { add(label to f) }

fun launchApp(ctx: Context, app: AppInfo) {
    runCatching { ctx.startActivity(app.intent()) }
}

fun openAppInfo(ctx: Context, pkg: String) {
    ctx.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun uninstallApp(ctx: Context, pkg: String) {
    ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun ActionSheet(title: String, actions: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            if (title.isNotEmpty()) Text(title, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            actions.forEach { (label, f) ->
                Text(label, Modifier.fillMaxWidth().clickable { onDismiss(); f() }.padding(horizontal = 24.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
fun TextPrompt(title: String, initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(v, { v = it }, singleLine = true) },
        confirmButton = { TextButton({ onDone(v.trim()); onDismiss() }) { Text(t("تأیید", "OK")) } },
        dismissButton = { TextButton(onDismiss) { Text(t("لغو", "Cancel")) } },
    )
}

fun shapeCorner(shape: Int, sz: Dp): Dp = when (shape) {
    1 -> sz / 2
    2 -> sz * 0.34f
    3 -> sz * 0.18f
    4 -> sz * 0.08f
    else -> sz * 0.3f
}

@Composable
fun BadgeDot(pkg: String, modifier: Modifier) {
    if (!Store.settings.badges) return
    val n = Badges.counts[pkg] ?: 0
    if (n <= 0) return
    Box(
        modifier.defaultMinSize(16.dp, 16.dp).clip(CircleShape).background(Color(0xFFFF3B30)).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) { Text(digits(if (n > 99) "99+" else "$n"), color = Color.White, fontSize = 10.sp) }
}

@Composable
fun AppCell(app: AppInfo, modifier: Modifier = Modifier, label: Boolean = true) {
    val s = Store.settings
    val sky = LocalSky.current
    val lvl = LocalSnow.current
    val sz = s.iconSize.dp
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.weatherCap(sky, lvl, shapeCorner(s.iconShape, sz), s.snowOnIcons)) {
            AppIcon(app, sz)
            BadgeDot(app.pkg, Modifier.align(Alignment.TopEnd))
        }
        if (label && s.showLabels) Text(
            app.label, color = Color.White, fontSize = s.labelSize.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            style = TextStyle(shadow = LabelShadow),
            modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
        )
    }
}

@Composable
fun FolderCell(item: HomeItem, modifier: Modifier = Modifier, label: Boolean = true) {
    val s = Store.settings
    val sky = LocalSky.current
    val lvl = LocalSnow.current
    val sz = s.iconSize.dp
    val shape = RoundedCornerShape(shapeCorner(s.iconShape, sz))
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(sz).weatherCap(sky, lvl, shapeCorner(s.iconShape, sz), s.snowOnIcons)
            .clip(shape).background(Color.White.copy(alpha = 0.28f)).padding(sz * 0.08f)) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                item.keys.take(4).chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { k -> AppRepo.map[k]?.let { AppIcon(it, sz * 0.38f) } }
                    }
                }
            }
        }
        if (label && s.showLabels) Text(
            item.name, color = Color.White, fontSize = s.labelSize.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            style = TextStyle(shadow = LabelShadow),
            modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
        )
    }
}
