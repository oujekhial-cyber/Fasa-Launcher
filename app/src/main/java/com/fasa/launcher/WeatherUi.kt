@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)

package com.fasa.launcher

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun hourOf(time: String) = time.substringAfter('T').take(5)
private fun isDayHour(time: String) = (hourOf(time).take(2).toIntOrNull() ?: 12) in 6..18

@Composable
fun WeatherCard(item: HomeItem, modifier: Modifier) {
    val s = Store.settings
    val w = WeatherRepo.current
    val fa = LocalFa.current
    val sky = LocalSky.current
    val lvl = LocalSnow.current
    val shape = RoundedCornerShape(26.dp)
    Dir {
        CompositionLocalProvider(LocalContentColor provides panelFg()) {
            Column(modifier.padding(4.dp).weatherCap(sky, lvl, 26.dp, s.snowOnIcons).panel(shape).padding(14.dp)) {
                Text(s.city.name(fa), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                if (w == null) {
                    Text(
                        if (WeatherRepo.loading) t("در حال دریافت…", "Loading…") else t("آب‌وهوا در دسترس نیست. برای تلاش دوباره بزنید.", "Weather unavailable. Tap to retry."),
                        fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp),
                    )
                } else {
                    val cur = skyOf(w.code)
                    val today = w.days.firstOrNull()
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(digits(tempStr(w.temp, s.celsius)), fontSize = 44.sp, fontWeight = FontWeight.Light)
                            val hl = today?.let { "  ${tempStr(it.max, s.celsius)} / ${tempStr(it.min, s.celsius)}" } ?: ""
                            Text(digits(skyLabel(cur, fa) + hl), fontSize = 13.sp, maxLines = 1)
                        }
                        Text(skyEmoji(cur, w.day), fontSize = 52.sp)
                    }
                    if (item.h >= 2) {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            w.hours.take(6).forEach { h ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(digits(hourOf(h.time)), fontSize = 11.sp)
                                    Text(skyEmoji(skyOf(h.code), isDayHour(h.time)), fontSize = 18.sp)
                                    Text(digits(tempStr(h.temp, s.celsius)), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    if (item.h >= 3) {
                        Spacer(Modifier.height(8.dp))
                        w.days.drop(1).take(4).forEach { d ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(dayName(d.date, fa), Modifier.weight(1f), fontSize = 13.sp)
                                Text(skyEmoji(skyOf(d.code), true), fontSize = 16.sp)
                                Text(digits("  ${tempStr(d.max, s.celsius)} / ${tempStr(d.min, s.celsius)}"), fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeatherSheet() {
    val s = Store.settings
    val fa = LocalFa.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val w = WeatherRepo.current
    ModalBottomSheet(onDismissRequest = { UI.weatherSheet = false }) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.city.name(fa), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { scope.launch { WeatherRepo.refresh(ctx, s.city) } }) { Icon(Icons.Default.Refresh, null) }
            }
            if (w != null) {
                val cur = skyOf(w.code)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(skyEmoji(cur, w.day), fontSize = 56.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(digits(tempStr(w.temp, s.celsius)), fontSize = 48.sp, fontWeight = FontWeight.Light)
                        Text(skyLabel(cur, fa))
                    }
                }
                Text(digits(t("احساس‌شده", "Feels like") + " ${tempStr(w.feels, s.celsius)}   " + t("رطوبت", "Humidity") + " ${w.hum}%   " +
                    t("باد", "Wind") + " ${Math.round(w.wind)} km/h"), modifier = Modifier.padding(vertical = 8.dp))
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    w.hours.take(6).forEach { h ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(digits(hourOf(h.time)), fontSize = 11.sp)
                            Text(skyEmoji(skyOf(h.code), isDayHour(h.time)), fontSize = 20.sp)
                            Text(digits(tempStr(h.temp, s.celsius)), fontSize = 12.sp)
                        }
                    }
                }
                HorizontalDivider()
                w.days.forEach { d ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(dayName(d.date, fa), Modifier.weight(1f))
                        Text(skyEmoji(skyOf(d.code), true), fontSize = 18.sp)
                        Text(digits("  💧${d.pop}%   ${tempStr(d.max, s.celsius)} / ${tempStr(d.min, s.celsius)}"))
                    }
                }
            } else {
                Text(if (WeatherRepo.loading) t("در حال دریافت…", "Loading…") else t("داده‌ای نیست. اتصال اینترنت را بررسی کنید.", "No data. Check your connection."))
            }
            Spacer(Modifier.height(12.dp))
            Text(t("شهرهای ذخیره‌شده", "Saved cities"), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                s.savedCities.forEach { c ->
                    InputChip(
                        selected = c.id == s.city.id,
                        onClick = { Store.update { it.copy(city = c) } },
                        label = { Text(c.name(fa)) },
                        trailingIcon = if (s.savedCities.size > 1) ({
                            Icon(Icons.Default.Close, null, Modifier.size(16.dp).clickable {
                                Store.update { st ->
                                    val left = st.savedCities.filter { it.id != c.id }
                                    st.copy(savedCities = left, city = if (st.city.id == c.id) left.first() else st.city)
                                }
                            })
                        }) else null,
                    )
                }
            }
            Button(onClick = { UI.cityPicker = true }, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)) {
                Text(t("انتخاب شهر", "Choose city"))
            }
        }
    }
}

@Composable
private fun Header(text: String) {
    Text(text, Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 16.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge)
}

@Composable
fun CityPicker(host: Host) {
    val fa = LocalFa.current
    var q by remember { mutableStateOf("") }
    var online by remember { mutableStateOf<List<City>>(emptyList()) }
    LaunchedEffect(q) {
        online = emptyList()
        if (q.trim().length >= 2) { delay(500); online = WeatherRepo.geocode(q.trim(), fa) }
    }
    val groups = remember(q) {
        val k = q.trim()
        IranCities.provinces.map { p ->
            p to p.cities.filter { k.isBlank() || it.fa.contains(k) || it.en.contains(k, true) || p.fa.contains(k) || p.en.contains(k, true) }
        }.filter { it.second.isNotEmpty() }
    }
    fun pick(c: City) {
        Store.update { s -> s.copy(city = c, savedCities = (listOf(c) + s.savedCities.filter { it.id != c.id }).take(8)) }
        UI.cityPicker = false
    }
    Dialog(onDismissRequest = { UI.cityPicker = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding().imePadding()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                    IconButton(onClick = { UI.cityPicker = false }) { Icon(Icons.Default.Close, null) }
                    Text(t("انتخاب شهر", "Choose city"), style = MaterialTheme.typography.titleLarge)
                }
                OutlinedTextField(q, { q = it }, singleLine = true,
                    placeholder = { Text(t("جستجوی شهر یا استان…", "Search city or province…")) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
                LazyColumn(Modifier.weight(1f)) {
                    item {
                        Row(Modifier.fillMaxWidth().clickable { host.locate { c -> if (c != null) pick(c) } }.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, null)
                            Spacer(Modifier.width(12.dp))
                            Text(t("موقعیت فعلی من", "Use my location"))
                        }
                    }
                    if (online.isNotEmpty()) {
                        stickyHeader { Header(t("نتایج جستجوی آنلاین", "Online results")) }
                        items(online) { c ->
                            Text(c.name(fa) + if (c.prov.isNotEmpty()) " — ${c.prov}" else "",
                                Modifier.fillMaxWidth().clickable { pick(c) }.padding(horizontal = 20.dp, vertical = 12.dp))
                        }
                    }
                    groups.forEach { (p, cs) ->
                        stickyHeader { Header(if (fa) p.fa else p.en) }
                        items(cs) { c ->
                            Text(c.name(fa), Modifier.fillMaxWidth().clickable { pick(c) }.padding(horizontal = 20.dp, vertical = 12.dp))
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}
