package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object ReminderNotificationHelper {
  private const val CHANNEL_ID = "overdue_debt_reminders"
  private const val NOTIFICATION_ID = 1001
  const val EXTRA_OPEN_BULK_REMINDERS = "open_bulk_reminders"

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
            CHANNEL_ID,
            "تذكير الديون المتأخرة",
            NotificationManager.IMPORTANCE_DEFAULT,
          )
          .apply {
            description = "تنبيهات دورية لإرسال تذكير واتساب للزبائن المتأخرين بضغطة واحدة"
          }
      val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      nm.createNotificationChannel(channel)
    }
  }

  fun showOverdueReminderNotification(context: Context, overdueCount: Int): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) return false
    }
    ensureChannel(context)

    val tapIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(EXTRA_OPEN_BULK_REMINDERS, true)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        0,
        tapIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val text =
      if (overdueCount > 0) {
        "لديك $overdueCount زبون متأخر عن التسديد. اضغط لإرسال تذكير واتساب الآن."
      } else {
        "اضغط لفتح شاشة التذكير الجماعي وإدارة متابعة الزبائن."
      }

    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle("تذكير سجل الديون الذكي")
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setContentIntent(pendingIntent)
        .setAutoCancel(true)
        .build()

    NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    return true
  }
}
