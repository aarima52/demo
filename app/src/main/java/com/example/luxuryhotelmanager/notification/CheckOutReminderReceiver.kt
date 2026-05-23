package com.example.luxuryhotelmanager.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.luxuryhotelmanager.R
import com.example.luxuryhotelmanager.data.db.HotelDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class CheckOutReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val database = HotelDatabase.getDatabase(context)
        val guestDao = database.guestDao()

        CoroutineScope(Dispatchers.IO).launch {
            // Get today's date range
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val startOfDay = cal.timeInMillis
            val endOfDay = startOfDay + 86400000L

            // Get guests checking out today (expected checkout is today)
            val allActive = guestDao.getGuestsByDateRange(startOfDay - 30L * 86400000L, endOfDay)
            val checkingOutToday = allActive.filter { guest ->
                !guest.isCheckedOut &&
                guest.checkOutDateTime in startOfDay..endOfDay
            }

            if (checkingOutToday.isEmpty()) return@launch

            val title = "Check-outs Today"
            val body = if (checkingOutToday.size == 1) {
                "${checkingOutToday[0].fullName} (Room ${checkingOutToday[0].roomNumber}) is checking out today"
            } else {
                "${checkingOutToday.size} guests are checking out today"
            }

            val notification = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID)
                .setSmallIcon(R.drawable.luxinn_logo)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(1001, notification)
            } catch (_: SecurityException) {
                // POST_NOTIFICATIONS permission not granted on Android 13+
            }
        }
    }
}
