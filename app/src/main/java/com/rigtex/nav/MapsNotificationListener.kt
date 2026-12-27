package com.rigtex.nav

import android.app.Notification
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Mendengarkan notifikasi aktif dari Google Maps dan meneruskannya sebagai
 * notifikasi ringkas berikon panah besar untuk Huawei Band 11,
 * dilengkapi filter anti-spam jarak agar Band tidak bergetar terus-menerus.
 */
class MapsNotificationListener : NotificationListenerService() {

    private var lastSentText: String? = null
    private var lastDirection: String? = null
    private var lastRoad: String? = null
    private var lastDistanceMeters: Int? = null
    private var lastSentAtMs: Long = 0L

    // Ikon panah jarang berubah, jadi hasil bacanya disimpan
    private var lastIconPixels: IntArray? = null
    private var lastIconResult: ArrowIcon.Result? = null

    override fun onCreate() {
        super.onCreate()
        NavigationNotificationHelper.ensureChannel(this)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        // Sebagian HP memutus layanan ini saat hemat daya; minta sistem menyambungkannya lagi
        requestRebind(ComponentName(this, MapsNotificationListener::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || !isMapsNavigation(sbn)) return
        if (!NavPreferences.isForwardingEnabled(this)) return

        val notification = sbn.notification
        val extras = notification.extras ?: return
        val iconPixels = drawLargeIcon(notification)
        val notice = MapsNotice(
            title = textOf(extras, Notification.EXTRA_TITLE),
            text = textOf(extras, Notification.EXTRA_TEXT).ifEmpty { textOf(extras, Notification.EXTRA_BIG_TEXT) },
            chip = textOf(extras, EXTRA_SHORT_CRITICAL_TEXT),
            icon = readIcon(iconPixels)
        )
        val nav = MapsNavParser.parse(notice)
        LastMapsNotice.current = LastMapsNotice(
            timeMillis = System.currentTimeMillis(),
            notice = notice,
            subText = textOf(extras, Notification.EXTRA_SUB_TEXT),
            category = notification.category,
            template = extras.getString(Notification.EXTRA_TEMPLATE),
            flags = notification.flags,
            iconPixels = iconPixels,
            result = nav
        )
        if (nav == null) return

        val directionLabel = DirectionArt.labelOf(nav.direction, nav.roundabout)
        val nowMs = SystemClock.elapsedRealtime()
        if (!shouldNotify(directionLabel, nav.road, nav.distanceMeters, nowMs)) return

        val (formattedTitle, formattedBody) = DirectionArt.formatNotification(
            context = this,
            distance = nav.distance,
            direction = nav.direction,
            roadOrDetail = nav.road,
            roundabout = nav.roundabout
        )

        val signature = "$formattedTitle|$formattedBody"
        if (signature == lastSentText) return

        lastSentText = signature
        lastDirection = directionLabel
        lastRoad = nav.road
        lastDistanceMeters = nav.distanceMeters
        lastSentAtMs = nowMs

        NavigationNotificationHelper.showNavigationNotification(
            context = this,
            title = formattedTitle,
            body = formattedBody
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null || !isMapsNavigation(sbn)) return
        lastSentText = null
        lastDirection = null
        lastRoad = null
        lastDistanceMeters = null
        lastSentAtMs = 0L
        NavigationNotificationHelper.cancelNavigationNotification(this)
    }

    /** Hanya notifikasi navigasi yang sedang berjalan, bukan promo atau ajakan memberi ulasan. */
    private fun isMapsNavigation(sbn: StatusBarNotification): Boolean {
        if (sbn.packageName != GOOGLE_MAPS_PACKAGE) return false
        val notification = sbn.notification ?: return false
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return false
        val running = Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE
        return notification.category == Notification.CATEGORY_NAVIGATION ||
            (notification.flags and running) != 0
    }

    private fun shouldNotify(
        direction: String,
        road: String,
        distanceMeters: Int?,
        nowMs: Long
    ): Boolean {
        if (lastSentAtMs == 0L) return true
        if (direction != lastDirection) return true
        if (road.isNotEmpty() && road != lastRoad) return true

        // Tetap kirim saat masuk titik belok kritis (<= 100 m atau <= 50 m)
        val prevMeters = lastDistanceMeters
        if (distanceMeters != null && prevMeters != null) {
            if (prevMeters > 100 && distanceMeters <= 100) return true
            if (prevMeters > 50 && distanceMeters <= 50) return true
        }

        val cooldownMs = NavPreferences.getCooldownSeconds(this) * 1_000L
        return cooldownMs <= 0L || (nowMs - lastSentAtMs) >= cooldownMs
    }

    /** Menggambar ikon besar notifikasi (panah belok Google Maps) ke kotak kecil untuk dibaca. */
    private fun drawLargeIcon(notification: Notification): IntArray? {
        val icon = notification.getLargeIcon() ?: return null
        return try {
            val drawable = icon.loadDrawable(this) ?: return null
            val size = ArrowIcon.SIZE
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(Canvas(bitmap))
            val pixels = IntArray(size * size)
            bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
            bitmap.recycle()
            pixels
        } catch (_: RuntimeException) {
            null // ikon tidak bisa digambar; arah dibaca dari teks saja
        }
    }

    private fun readIcon(pixels: IntArray?): ArrowIcon.Result? {
        if (pixels == null) return null
        if (!pixels.contentEquals(lastIconPixels)) {
            lastIconPixels = pixels
            lastIconResult = ArrowIcon.read(pixels, ArrowIcon.SIZE)
        }
        return lastIconResult
    }

    companion object {
        private const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"

        // Teks pendek chip status bar, ada sejak Android 16
        private const val EXTRA_SHORT_CRITICAL_TEXT = "android.shortCriticalText"

        private fun textOf(extras: Bundle, key: String): String =
            extras.getCharSequence(key)?.toString()?.trim().orEmpty()
    }
}
