package com.fasa.launcher

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.util.concurrent.TimeUnit

enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, THUNDER }

/** WMO weather code (Open-Meteo) to a simple sky type. */
fun skyOf(code: Int) = when (code) {
    0 -> Sky.CLEAR
    1, 2 -> Sky.PARTLY
    3 -> Sky.CLOUDY
    45, 48 -> Sky.FOG
    51, 53, 55, 56, 57 -> Sky.DRIZZLE
    61, 63, 65, 66, 67, 80, 81, 82 -> Sky.RAIN
    71, 73, 75, 77, 85, 86 -> Sky.SNOW
    95, 96, 99 -> Sky.THUNDER
    else -> Sky.CLOUDY
}

fun skyLabel(s: Sky, fa: Boolean) = when (s) {
    Sky.CLEAR -> if (fa) "صاف" else "Clear"
    Sky.PARTLY -> if (fa) "نیمه‌ابری" else "Partly cloudy"
    Sky.CLOUDY -> if (fa) "ابری" else "Cloudy"
    Sky.FOG -> if (fa) "مه‌آلود" else "Foggy"
    Sky.DRIZZLE -> if (fa) "نم‌نم باران" else "Drizzle"
    Sky.RAIN -> if (fa) "بارانی" else "Rain"
    Sky.SNOW -> if (fa) "برفی" else "Snow"
    Sky.THUNDER -> if (fa) "رعدوبرق" else "Thunderstorm"
}

fun skyEmoji(s: Sky, day: Boolean) = when (s) {
    Sky.CLEAR -> if (day) "☀️" else "🌙"
    Sky.PARTLY -> if (day) "⛅" else "☁️"
    Sky.CLOUDY -> "☁️"
    Sky.FOG -> "🌫️"
    Sky.DRIZZLE -> "🌦️"
    Sky.RAIN -> "🌧️"
    Sky.SNOW -> "❄️"
    Sky.THUNDER -> "⛈️"
}

fun effectiveSky(s: Settings, w: Weather?): Sky = when (s.effectMode) {
    1 -> Sky.SNOW
    2 -> Sky.RAIN
    3 -> Sky.THUNDER
    4 -> Sky.FOG
    5 -> Sky.CLEAR
    else -> w?.let { skyOf(it.code) } ?: Sky.CLEAR
}

fun tempStr(c: Double, celsius: Boolean): String {
    val v = if (celsius) c else c * 9 / 5 + 32
    return "${Math.round(v).toInt()}°"
}

@Serializable data class WDay(val date: String, val code: Int, val max: Double, val min: Double, val pop: Int)
@Serializable data class WHour(val time: String, val temp: Double, val code: Int)
@Serializable
data class Weather(
    val updated: Long, val temp: Double, val feels: Double, val code: Int, val day: Boolean,
    val hum: Int, val wind: Double, val days: List<WDay>, val hours: List<WHour>,
)

fun dayName(date: String, fa: Boolean): String = runCatching {
    val d = LocalDate.parse(date)
    if (fa) Cal.faDay(d.dayOfWeek) else d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)
}.getOrDefault(date)

object WeatherRepo {
    var current by mutableStateOf<Weather?>(null)
    var loading by mutableStateOf(false)
    var failed by mutableStateOf(false)

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("fasa_weather", Context.MODE_PRIVATE)

    fun loadCached(ctx: Context, city: City) {
        current = sp(ctx).getString(city.id, null)
            ?.let { runCatching { AppJson.decodeFromString<Weather>(it) }.getOrNull() }
    }

    fun stale() = current?.let { System.currentTimeMillis() - it.updated > 20 * 60_000L } ?: true

    suspend fun refresh(ctx: Context, city: City): Boolean {
        loading = true
        val w = withContext(Dispatchers.IO) { runCatching { fetch(city) }.getOrNull() }
        loading = false
        if (w == null) { failed = true; return false }
        failed = false
        sp(ctx).edit().putString(city.id, AppJson.encodeToString(w)).apply()
        if (Store.settings.city.id == city.id) current = w
        return true
    }

    private fun get(u: String): String {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        try { return c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    private fun fetch(c: City): Weather {
        val u = "https://api.open-meteo.com/v1/forecast?latitude=${c.lat}&longitude=${c.lon}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,is_day,wind_speed_10m" +
            "&hourly=temperature_2m,weather_code" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=7&forecast_hours=12"
        val j = JSONObject(get(u))
        val cur = j.getJSONObject("current")
        val d = j.getJSONObject("daily"); val h = j.getJSONObject("hourly")
        val dt = d.getJSONArray("time"); val dc = d.getJSONArray("weather_code")
        val dmax = d.getJSONArray("temperature_2m_max"); val dmin = d.getJSONArray("temperature_2m_min")
        val dp = d.getJSONArray("precipitation_probability_max")
        val ht = h.getJSONArray("time"); val hc = h.getJSONArray("weather_code"); val htemp = h.getJSONArray("temperature_2m")
        return Weather(
            updated = System.currentTimeMillis(),
            temp = cur.getDouble("temperature_2m"),
            feels = cur.getDouble("apparent_temperature"),
            code = cur.getInt("weather_code"),
            day = cur.getInt("is_day") == 1,
            hum = cur.getInt("relative_humidity_2m"),
            wind = cur.getDouble("wind_speed_10m"),
            days = List(dt.length()) { i -> WDay(dt.getString(i), dc.getInt(i), dmax.getDouble(i), dmin.getDouble(i), dp.optInt(i, 0)) },
            hours = List(ht.length()) { i -> WHour(ht.getString(i), htemp.getDouble(i), hc.getInt(i)) },
        )
    }

    /** Online search for any Iranian place (Open-Meteo geocoding). */
    suspend fun geocode(q: String, fa: Boolean): List<City> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(q, "UTF-8")}" +
                "&count=20&language=${if (fa) "fa" else "en"}&format=json"
            val r = JSONObject(get(url)).optJSONArray("results") ?: return@runCatching emptyList<City>()
            (0 until r.length()).map { r.getJSONObject(it) }
                .filter { it.optString("country_code") == "IR" }
                .map { City(it.getString("name"), it.getString("name"), it.getDouble("latitude"), it.getDouble("longitude"), it.optString("admin1")) }
        }.getOrDefault(emptyList())
    }
}

class WeatherWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        Store.init(applicationContext)
        return if (WeatherRepo.refresh(applicationContext, Store.settings.city)) Result.success() else Result.retry()
    }
}

fun scheduleWeather(ctx: Context) {
    val req = PeriodicWorkRequestBuilder<WeatherWorker>(1, TimeUnit.HOURS)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("weather", ExistingPeriodicWorkPolicy.KEEP, req)
}
