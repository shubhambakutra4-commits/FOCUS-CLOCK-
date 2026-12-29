package com.example.timeapp

import android.app.*
import android.content.*
import android.media.AudioAttributes
import android.media.RingtoneManager

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val channel = NotificationChannel("timer", "Timer", NotificationManager.IMPORTANCE_HIGH)
        channel.setSound(sound, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        channel.enableVibration(true)
        manager.createNotificationChannel(channel)
        val open = PendingIntent.getActivity(context, 2,
            Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val note = Notification.Builder(context, "timer")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Time is up")
            .setContentText("Tap to stop the alarm")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        note.flags = note.flags or Notification.FLAG_INSISTENT
        manager.notify(1, note)
    }
}
