package com.rigtex.nav

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Notifikasi navigasi Google Maps yang terakhir diterima, untuk layar "Data Maps Terakhir".
 * Hanya disimpan di memori HP dan hilang saat aplikasi ditutup sistem.
 */
class LastMapsNotice(
    private val timeMillis: Long,
    private val notice: MapsNotice,
    private val subText: String,
    private val category: String?,
    private val template: String?,
    private val flags: Int,
    private val iconPixels: IntArray?,
    private val result: NavInstruction?
) {
    /** Ringkasan satu baris, misalnya "200 m · KIRI". */
    val summary: String
        get() = result?.let {
            listOfNotNull(it.distance, DirectionArt.labelOf(it.direction, it.roundabout)).joinToString(" · ")
        } ?: "Tidak dikenali"

    /** Rincian lengkap untuk disalin bila arah di Band tidak sesuai. */
    fun details(): String = buildString {
        appendLine("Jam      : " + SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timeMillis)))
        appendLine("Hasil    : $summary")
        appendLine("Jalan    : ${result?.road.orDash()}")
        appendLine("Judul    : ${notice.title.orDash()}")
        appendLine("Teks     : ${notice.text.orDash()}")
        appendLine("Subteks  : ${subText.orDash()}")
        appendLine("Chip     : ${notice.chip.orDash()}")
        appendLine("Kategori : ${category.orDash()}")
        appendLine("Gaya     : ${template?.substringAfterLast('$').orDash()}")
        appendLine("Tanda    : 0x${flags.toString(16)}")
        val icon = notice.icon
        appendLine(
            "Ikon     : " + when {
                iconPixels == null -> "tidak ada atau tidak bisa digambar"
                icon == null -> "tidak dikenali"
                else -> DirectionArt.labelOf(icon.type, icon.roundabout)
            }
        )
        if (iconPixels != null) append(ArrowIcon.toText(iconPixels, ArrowIcon.SIZE))
    }

    private fun String?.orDash() = if (isNullOrEmpty()) "-" else this

    companion object {
        @Volatile
        var current: LastMapsNotice? = null
    }
}
