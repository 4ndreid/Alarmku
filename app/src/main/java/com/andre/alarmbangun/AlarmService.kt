package com.andre.alarmbangun
import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.*
import android.os.*

class AlarmService : Service() {
  private var mp: MediaPlayer? = null
  private val h = Handler(Looper.getMainLooper())
  override fun onBind(i: Intent?): IBinder? = null

  override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
    val id = i?.getStringExtra("id") ?: ""
    val a = Alarms.find(this, id)
    val nm = getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel("alarm", "Alarm", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null); enableVibration(false) })
    val ring = Intent(this, RingActivity::class.java).putExtra("id", id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val pi = PendingIntent.getActivity(this, 2, ring, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val n = Notification.Builder(this, "alarm").setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle(a?.optString("label") ?: "Alarm").setContentText("Ketuk, lalu jawab soal untuk mematikan alarm")
      .setCategory(Notification.CATEGORY_ALARM).setOngoing(true).setFullScreenIntent(pi, true).setContentIntent(pi).build()
    startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)

    val vol = a?.optInt("vol", 90) ?: 90
    val esc = a?.optBoolean("esc", true) ?: true
    val am = getSystemService(AudioManager::class.java)
    val t0 = System.currentTimeMillis()
    try {
      val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
      mp = MediaPlayer().apply {
        setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        setDataSource(this@AlarmService, uri); isLooping = true
        setWakeMode(this@AlarmService, PowerManager.PARTIAL_WAKE_LOCK); prepare(); start()
      }
    } catch (e: Exception) {}
    // Tiap detik: kunci volume alarm (tombol volume tidak bisa dipakai untuk membisukan) dan naikkan pelan-pelan.
    h.post(object : Runnable { override fun run() {
      am.setStreamVolume(AudioManager.STREAM_ALARM, (am.getStreamMaxVolume(AudioManager.STREAM_ALARM) * vol / 100).coerceAtLeast(1), 0)
      val g = if (esc) minOf(1f, 0.15f + (System.currentTimeMillis() - t0) / 45000f) else 1f
      mp?.setVolume(g, g); h.postDelayed(this, 1000) } })
    getSystemService(Vibrator::class.java).vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 300, 600, 900), 0))
    try { startActivity(ring) } catch (e: Exception) {}
    return START_NOT_STICKY
  }

  override fun onDestroy() {
    h.removeCallbacksAndMessages(null)
    mp?.release(); mp = null
    getSystemService(Vibrator::class.java).cancel()
    super.onDestroy()
  }
}
