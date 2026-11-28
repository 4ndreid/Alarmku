package com.andre.alarmbangun
import android.app.*
import android.content.*
import org.json.*
import java.util.*

object Alarms {
  fun save(c: Context, j: String) { c.getSharedPreferences("a", 0).edit().putString("j", j).apply() }
  fun load(c: Context): JSONArray = try { JSONArray(c.getSharedPreferences("a", 0).getString("j", "[]")) } catch (e: Exception) { JSONArray() }
  fun find(c: Context, id: String): JSONObject? { val a = load(c); for (i in 0 until a.length()) if (a.getJSONObject(i).optString("id") == id) return a.getJSONObject(i); return null }

  private fun next(o: JSONObject, after: Long): Long? {
    val p = o.getString("time").split(":"); val days = o.optJSONArray("days")
    for (b in 0..8) {
      val c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, b)
      c.set(Calendar.HOUR_OF_DAY, p[0].toInt()); c.set(Calendar.MINUTE, p[1].toInt()); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
      val ok = days == null || days.length() == 0 || (0 until days.length()).any { days.getInt(it) == c.get(Calendar.DAY_OF_WEEK) - 1 }
      if (ok && c.timeInMillis > after) return c.timeInMillis
    }
    return null
  }

  /** Pasang satu alarm sistem untuk alarm aktif yang paling dekat. */
  fun reschedule(c: Context) {
    val am = c.getSystemService(AlarmManager::class.java)
    val arr = load(c); var best: Long? = null; var bid = ""
    val now = System.currentTimeMillis() + 1000
    for (i in 0 until arr.length()) {
      val o = arr.getJSONObject(i); if (!o.optBoolean("on")) continue
      val t = next(o, now) ?: continue
      if (best == null || t < best) { best = t; bid = o.optString("id") }
    }
    val fl = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    val pi = PendingIntent.getBroadcast(c, 1, Intent(c, AlarmReceiver::class.java).putExtra("id", bid), fl)
    if (best == null) { am.cancel(pi); return }
    val show = PendingIntent.getActivity(c, 3, Intent(c, MainActivity::class.java), fl)
    try { am.setAlarmClock(AlarmManager.AlarmClockInfo(best, show), pi) } catch (e: SecurityException) {}
  }
}

class AlarmReceiver : BroadcastReceiver() {
  override fun onReceive(c: Context, i: Intent) {
    val id = i.getStringExtra("id") ?: return
    c.startForegroundService(Intent(c, AlarmService::class.java).putExtra("id", id))
    Alarms.reschedule(c)
  }
}

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(c: Context, i: Intent) { Alarms.reschedule(c) }
}
