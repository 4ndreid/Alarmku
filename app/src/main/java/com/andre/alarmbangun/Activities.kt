package com.andre.alarmbangun
import android.Manifest
import android.app.*
import android.content.*
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebView

class Bridge(private val a: Activity) {
  @JavascriptInterface fun load(): String = Alarms.load(a).toString()
  @JavascriptInterface fun sync(j: String) { Alarms.save(a, j); Alarms.reschedule(a) }
  @JavascriptInterface fun done() {
    a.stopService(Intent(a, AlarmService::class.java))
    if (a is RingActivity) a.runOnUiThread { a.finish() }
  }
}

private fun web(a: Activity): WebView = WebView(a).apply {
  settings.javaScriptEnabled = true; settings.domStorageEnabled = true
  addJavascriptInterface(Bridge(a), "Android")
}

class MainActivity : Activity() {
  private lateinit var w: WebView
  private var paused = false
  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    w = web(this); setContentView(w); w.loadUrl("file:///android_asset/index.html")
    if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    if (Build.VERSION.SDK_INT >= 31 && !getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
      startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
    if (Build.VERSION.SDK_INT >= 34 && !getSystemService(NotificationManager::class.java).canUseFullScreenIntent())
      startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
  }
  override fun onPause() { paused = true; super.onPause() }
  override fun onResume() { super.onResume(); if (paused) { paused = false; w.reload() } }
}

class RingActivity : Activity() {
  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    setShowWhenLocked(true); setTurnScreenOn(true)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    val w = web(this); setContentView(w)
    w.loadUrl("file:///android_asset/index.html?ring=" + (intent.getStringExtra("id") ?: ""))
  }
  override fun onBackPressed() {}
  override fun onKeyDown(k: Int, e: KeyEvent): Boolean =
    if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN) true else super.onKeyDown(k, e)
}
