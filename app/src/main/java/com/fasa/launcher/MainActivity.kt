package com.fasa.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.LocationManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import kotlin.math.ceil

object Nav {
    var homeTick by mutableIntStateOf(0)
}

class MainActivity : ComponentActivity() {
    private val reqCfg = 4711
    private var pendingId = -1
    private var pendingLoc: ((City?) -> Unit)? = null

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { AppRepo.load(applicationContext) }
    }

    private val bindLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) afterBind(pendingId) else cancelPending()
    }
    private val createDoc = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { u ->
            runCatching { contentResolver.openOutputStream(u)?.use { it.write(Store.exportJson().toByteArray()) } }
                .onSuccess { toast(if (isFa()) "پشتیبان ذخیره شد" else "Backup saved") }
        }
    }
    private val openDoc = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { u ->
            val txt = runCatching { contentResolver.openInputStream(u)?.bufferedReader()?.readText() }.getOrNull()
            val ok = txt != null && Store.import(txt)
            toast(if (ok) (if (isFa()) "بازگردانی شد" else "Backup restored") else (if (isFa()) "فایل نامعتبر است" else "Invalid file"))
        }
    }
    private val locPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) deliverLocation() else { pendingLoc?.invoke(null); pendingLoc = null }
    }

    private val host by lazy {
        Host(
            pickWallpaper = { startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), null)) },
            locate = ::locate,
            exportBackup = { createDoc.launch("fasa-launcher-backup.json") },
            importBackup = { openDoc.launch(arrayOf("application/json", "*/*")) },
            addWidget = ::addWidget,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        UI.app = applicationContext
        AppRepo.load(this)
        WidgetHost.init(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        window.isNavigationBarContrastEnforced = false
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED); addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, pkgReceiver, f, ContextCompat.RECEIVER_EXPORTED)
        setContent { FasaTheme { Root(host) } }
    }

    override fun onStart() { super.onStart(); runCatching { WidgetHost.host.startListening() } }
    override fun onStop() { super.onStop(); runCatching { WidgetHost.host.stopListening() } }
    override fun onDestroy() { super.onDestroy(); runCatching { unregisterReceiver(pkgReceiver) } }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) Nav.homeTick++
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    // ---- widgets ----
    private fun addWidget(info: AppWidgetProviderInfo) {
        val id = WidgetHost.host.allocateAppWidgetId()
        pendingId = id
        if (WidgetHost.mgr.bindAppWidgetIdIfAllowed(id, info.provider)) afterBind(id)
        else bindLauncher.launch(
            Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
        )
    }

    private fun afterBind(id: Int) {
        val info = WidgetHost.mgr.getAppWidgetInfo(id)
        if (info?.configure != null) {
            runCatching { WidgetHost.host.startAppWidgetConfigureActivityForResult(this, id, 0, reqCfg, null) }
                .onFailure { place(id) }
        } else place(id)
    }

    private fun cancelPending() {
        if (pendingId != -1) runCatching { WidgetHost.host.deleteAppWidgetId(pendingId) }
        pendingId = -1
    }

    private fun place(id: Int) {
        val info = WidgetHost.mgr.getAppWidgetInfo(id) ?: return
        val s = Store.settings
        val dm = resources.displayMetrics
        val cw = (dm.widthPixels - 16 * dm.density) / s.cols
        val ch = (dm.heightPixels * 0.62f) / s.rows
        val w = ceil(info.minWidth / cw).toInt().coerceIn(1, s.cols)
        val h = ceil(info.minHeight / ch).toInt().coerceIn(1, s.rows)
        Ops.addWidget(id, w, h)
        pendingId = -1
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == reqCfg) { if (resultCode == RESULT_OK) place(pendingId) else cancelPending() }
    }

    // ---- location (optional, for weather) ----
    private fun locate(cb: (City?) -> Unit) {
        pendingLoc = cb
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) deliverLocation()
        else locPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    @SuppressLint("MissingPermission")
    private fun deliverLocation() {
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val loc = runCatching { lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time } }.getOrNull()
        val cb = pendingLoc
        pendingLoc = null
        if (loc == null) { toast(if (isFa()) "موقعیت در دسترس نیست" else "Location unavailable"); cb?.invoke(null) }
        else cb?.invoke(City("موقعیت من", "My location", loc.latitude, loc.longitude))
    }
}
