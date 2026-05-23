package com.example.luxuryhotelmanager.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.luxuryhotelmanager.MainActivity
import com.example.luxuryhotelmanager.R

class ReminderBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val bookingId = intent.getLongExtra("BOOKING_ID", -1)
        val guestName = intent.getStringExtra("GUEST_NAME") ?: "A guest"

        showNotification(context, bookingId, guestName)
    }

    private fun showNotification(context: Context, bookingId: Long, guestName: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "advance_booking_reminders"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Advance Booking Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders for upcoming advance bookings"
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Intent to open the app (can be deep linked if needed later)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            bookingId.toInt(),
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.luxinn_logo) // Assuming luxinn_logo is a valid drawable for small icon (or another suitable icon)
            .setContentTitle("Advance Booking Reminder")
            .setContentText("Reminder for $guestName's upcoming advance booking.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(bookingId.toInt(), notification)
    }
}
