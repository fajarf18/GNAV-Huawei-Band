package com.rigtex.nav

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Helper untuk membuat Notification Channel `rigtexnav_channel` serta mengirim dan
 * menghapus notifikasi navigasi agar diteruskan oleh Huawei Health ke Huawei Band.
 */
object NavigationNotificationHelper {

    const val CHANNEL_ID = "rigtexnav_channel"
    private const val CHANNEL_NAME = "Navigasi RIGTEXNAV"
    private const val NOTIFICATION_ID = 1001

    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingCancelRunnable: Runnable? = null

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Meneruskan instruksi arah Google Maps ke ${context.getString(R.string.device_name)}"
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun hasPostNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }
        // Android 12 ke bawah tidak punya izin ini, tetapi notifikasi aplikasi tetap bisa dimatikan
        return context.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() ?: false
    }

    fun showNavigationNotification(context: Context, title: String, body: String): Boolean {
        if (!hasPostNotificationPermission(context)) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        ensureChannel(context)

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nav_arrow)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(Notification.CATEGORY_NAVIGATION)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setAutoCancel(false)

        if (body.isNotEmpty()) {
            builder.setStyle(Notification.BigTextStyle().bigText(body))
        }

        return try {
            manager.notify(NOTIFICATION_ID, builder.build())
            scheduleAutoDismiss(context.applicationContext)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelNavigationNotification(context: Context) {
        pendingCancelRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingCancelRunnable = null
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }

    private fun scheduleAutoDismiss(appContext: Context) {
        pendingCancelRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingCancelRunnable = null

        val delaySeconds = NavPreferences.getAutoDismissSeconds(appContext)
        if (delaySeconds <= 0) return

        val runnable = Runnable {
            appContext.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
            pendingCancelRunnable = null
        }
        pendingCancelRunnable = runnable
        mainHandler.postDelayed(runnable, delaySeconds * 1_000L)
    }
}
