package com.example.timeapp

import android.app.*
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.*
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html")
        setContentView(web)
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
    }

    private fun alarmIntent() = PendingIntent.getBroadcast(
        this, 0, Intent(this, TimerReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun hasUsageAccess(): Boolean {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun todayUsage(): Map<String, Long> {
        val now = System.currentTimeMillis()
        val midnight = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val manager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val events = manager.queryEvents(midnight - 3 * 3600_000L, now)
        val totals = HashMap<String, Long>()
        var app: String? = null
        var screen: String? = null
        var start = 0L
        fun close(end: Long) {
            val current = app ?: return
            val used = end - maxOf(start, midnight)
            if (used > 0) totals[current] = (totals[current] ?: 0L) + used
            app = null
        }
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            when (e.eventType) {
                1 -> { // screen of an app opened
                    if (app != e.packageName) { close(e.timeStamp); app = e.packageName; start = e.timeStamp }
                    screen = e.className
                }
                2 -> if (app == e.packageName && screen == e.className) close(e.timeStamp)
                16, 26 -> close(e.timeStamp) // screen off or shutdown
            }
        }
        close(now)
        return totals
    }

    inner class Bridge {
        @JavascriptInterface
        fun start(endAt: String) {
            val manager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val open = PendingIntent.getActivity(this@MainActivity, 1,
                Intent(this@MainActivity, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(endAt.toLong(), open), alarmIntent())
        }

        @JavascriptInterface
        fun cancel() {
            (getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(alarmIntent())
            stopRing()
        }

        @JavascriptInterface
        fun stopRing() {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(1)
        }

        @JavascriptInterface
        fun askUsage() = startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))

        @JavascriptInterface
        fun usage(): String {
            if (!hasUsageAccess()) return JSONObject().put("ok", false).toString()
            val list = JSONArray()
            todayUsage().entries.sortedByDescending { it.value }.forEach {
                val name = try {
                    packageManager.getApplicationLabel(packageManager.getApplicationInfo(it.key, 0)).toString()
                } catch (x: Exception) { it.key }
                list.put(JSONObject().put("n", name).put("ms", it.value))
            }
            return JSONObject().put("ok", true).put("apps", list).toString()
        }
    }
}
