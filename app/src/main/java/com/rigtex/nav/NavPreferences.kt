package com.rigtex.nav

import android.content.Context

/**
 * Penyimpanan pengaturan offline aplikasi RIGTEXNAV menggunakan SharedPreferences.
 */
object NavPreferences {

    private const val PREFS_NAME = "rigtexnav_prefs"
    private const val KEY_FORWARDING_ENABLED = "forwarding_enabled"
    private const val KEY_AUTO_DISMISS_SEC = "auto_dismiss_sec"
    private const val KEY_COOLDOWN_SEC = "cooldown_sec"
    private const val KEY_ARROW_STYLE = "arrow_style"

    private val AUTO_DISMISS_OPTIONS = listOf(3, 5, 8, 0)
    private val COOLDOWN_OPTIONS = listOf(5, 10, 0)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isForwardingEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FORWARDING_ENABLED, true)

    fun setForwardingEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_FORWARDING_ENABLED, enabled).apply()
    }

    fun getAutoDismissSeconds(context: Context): Int =
        prefs(context).getInt(KEY_AUTO_DISMISS_SEC, 5)

    fun setAutoDismissSeconds(context: Context, seconds: Int) {
        prefs(context).edit().putInt(KEY_AUTO_DISMISS_SEC, seconds.coerceIn(0, 300)).apply()
    }

    fun cycleAutoDismissSeconds(context: Context): Int {
        val current = getAutoDismissSeconds(context)
        val idx = AUTO_DISMISS_OPTIONS.indexOf(current)
        val next = AUTO_DISMISS_OPTIONS[(idx + 1) % AUTO_DISMISS_OPTIONS.size]
        setAutoDismissSeconds(context, next)
        return next
    }

    fun formatAutoDismissLabel(seconds: Int): String =
        if (seconds <= 0) "Tetap Tampil" else "$seconds detik"

    fun getCooldownSeconds(context: Context): Int =
        prefs(context).getInt(KEY_COOLDOWN_SEC, 5)

    fun setCooldownSeconds(context: Context, seconds: Int) {
        prefs(context).edit().putInt(KEY_COOLDOWN_SEC, seconds.coerceIn(0, 300)).apply()
    }

    fun cycleCooldownSeconds(context: Context): Int {
        val current = getCooldownSeconds(context)
        val idx = COOLDOWN_OPTIONS.indexOf(current)
        val next = COOLDOWN_OPTIONS[(idx + 1) % COOLDOWN_OPTIONS.size]
        setCooldownSeconds(context, next)
        return next
    }

    fun formatCooldownLabel(seconds: Int): String =
        if (seconds <= 0) "Langsung (Tanpa Jeda)" else "Jeda $seconds detik"

    /** Gaya panah yang cocok untuk model Band ini; yang pertama adalah pilihan awal. */
    fun getAvailableStyles(context: Context): List<DirectionArt.Style> {
        val names = context.getString(R.string.arrow_styles).split(",")
        return DirectionArt.Style.entries.filter { it.name in names }.sortedBy { names.indexOf(it.name) }
    }

    fun getArrowStyle(context: Context): DirectionArt.Style {
        val styles = getAvailableStyles(context)
        val name = prefs(context).getString(KEY_ARROW_STYLE, null)
        return styles.firstOrNull { it.name == name } ?: styles.first()
    }

    fun setArrowStyle(context: Context, style: DirectionArt.Style) {
        prefs(context).edit().putString(KEY_ARROW_STYLE, style.name).apply()
    }
}
