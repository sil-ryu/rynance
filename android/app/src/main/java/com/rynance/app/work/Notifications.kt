package com.rynance.app.work

import android.Manifest
import android.annotation.SuppressLint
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
import com.rynance.app.MainActivity
import com.rynance.app.R
import com.rynance.app.data.remote.dto.AllocationRunDto
import com.rynance.app.domain.model.Money

object Notifications {
    const val CHANNEL_ID = "rynance_alerts"
    private const val ID_ALLOCATION = 1001
    private const val ID_LOW_SAFE_SPEND = 1002
    private const val JADE_ARGB = 0xFF4FD1A5.toInt()

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun notifyAllocations(context: Context, runs: List<AllocationRunDto>) {
        if (runs.isEmpty()) return
        val income = runs.sumOf { it.incomeMinor }
        val vault = runs.sumOf { it.vaultMinor }
        val invest = runs.sumOf { it.investShortMinor + it.investLongMinor }
        val allowance = runs.sumOf { it.allowanceMinor }
        post(
            context,
            ID_ALLOCATION,
            title = "Income sealed: ${Money.format(income)}",
            text = "Vault ${Money.format(vault)} · Forge ${Money.format(invest)} · " +
                "Purse ${Money.format(allowance)}. The plan held.",
        )
    }

    fun notifyLowSafeSpend(context: Context, dailySafeSpendMinor: Long, daysUntilPayday: Int) {
        post(
            context,
            ID_LOW_SAFE_SPEND,
            title = "Daily safe spend is low",
            text = "Only ${Money.format(dailySafeSpendMinor)} per day for the next $daysUntilPayday days " +
                "until payday. Breathe before you buy.",
        )
    }

    @SuppressLint("MissingPermission") // checked in canPost()
    private fun post(context: Context, id: Int, title: String, text: String) {
        if (!canPost(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_rynance)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setColor(JADE_ARGB)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Permission revoked between check and post; nothing to do.
        }
    }
}
