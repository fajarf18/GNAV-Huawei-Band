package com.rigtex.nav

import android.content.Context

/**
 * Menyediakan representasi panah besar berbasis blok emoji berwarna & segitiga arah
 * dengan perataan posisi mengikuti arah belokan untuk layar Huawei Band. Gaya yang tersedia per model ada di res/values/device.xml.
 */
object DirectionArt {

    private const val PREFS_NAME = "rigtexnav_prefs"
    private const val KEY_STYLE = "arrow_style"

    // Pengisi gelap untuk menggeser posisi panah ke tengah/kanan tanpa di-trim oleh Band
    private const val D = "⬛"

    enum class Style(val label: String) {
        BIG_ARROW("Panah Besar 1 (⬆️█)"),
        BIG_ARROW_EMOJI("Panah Besar 2 (⬆️⬜)"),
        COLORED_POSITIONED("Aksen Kuning (🟨▶)"),
        WHITE_POSITIONED("Putih (⬜▶)"),
        CLEAN_EMOJI("Emoji Tunggal"),

        // Tanpa emoji, untuk Band yang tidak bisa menampilkannya
        BLOCK("Panah Blok (█)"),
        BLOCK_CLEAN("Panah Blok tanpa titik"),
        BLOCK_DOTS("Panah Blok latar titik"),
        LETTERS("Panah Huruf (<<<)")
    }

    enum class Type(val shortLabel: String) {
        U_TURN("PUTAR"),
        ROUNDABOUT("BUNDARAN"),
        SLIGHT_LEFT("SERONG KIRI"),
        SLIGHT_RIGHT("SERONG KANAN"),
        LEFT("KIRI"),
        RIGHT("KANAN"),
        STRAIGHT("LURUS"),
        DESTINATION("TUJUAN"),
        DEFAULT("NAVIGASI")
    }

    private val RULES: List<Pair<List<String>, Type>> = listOf(
        listOf("putar balik", "u-turn") to Type.U_TURN,
        listOf("bundaran", "roundabout") to Type.ROUNDABOUT,
        listOf("serong kiri", "slight left", "keep left") to Type.SLIGHT_LEFT,
        listOf("serong kanan", "slight right", "keep right") to Type.SLIGHT_RIGHT,
        listOf("belok kiri", "turn left", "kiri", "left") to Type.LEFT,
        listOf("belok kanan", "turn right", "kanan", "right") to Type.RIGHT,
        listOf("lurus", "straight", "continue") to Type.STRAIGHT,
        listOf("tujuan", "arrived", "destination") to Type.DESTINATION
    )

    // Dicocokkan per kata utuh, supaya "Jl. Bright" tidak terbaca sebagai "right"
    private val RULE_PATTERNS: List<Pair<Regex, Type>> = RULES.map { (keywords, type) ->
        val anyKeyword = keywords.joinToString("|") { Regex.escape(it) }
        Regex("""(?<!\p{L})(?:$anyKeyword)(?!\p{L})""", RegexOption.IGNORE_CASE) to type
    }

    fun resolve(instruction: String): Type =
        RULE_PATTERNS.firstOrNull { (pattern, _) -> pattern.containsMatchIn(instruction) }?.second
            ?: Type.DEFAULT

    fun getSelectedStyle(context: Context): Style =
        NavPreferences.getArrowStyle(context)

    fun setSelectedStyle(context: Context, style: Style) {
        NavPreferences.setArrowStyle(context, style)
    }

    fun formatNotification(
        context: Context,
        distance: String?,
        direction: Type,
        roadOrDetail: String,
        roundabout: Boolean = false
    ): Pair<String, String> {
        val style = getSelectedStyle(context)
        val label = labelOf(direction, roundabout)
        val separator = if (style == Style.LETTERS) "-" else "·"
        val plainTitle = if (!distance.isNullOrBlank()) "$distance $separator $label" else label
        val bigArrow = style == Style.BIG_ARROW || style == Style.BIG_ARROW_EMOJI
        val title = if (bigArrow) "${BigArrow.titleIcon(direction)} $plainTitle" else plainTitle

        val art = renderArt(direction, style)
        val shortRoad = shortenRoad(roadOrDetail.trim())
        val body = if (shortRoad.isNotBlank()) "$art\n$shortRoad" else art
        return title to body
    }

    /** Memotong nama jalan panjang di batas kata. */
    internal fun shortenRoad(road: String, max: Int = 28): String {
        if (road.length <= max) return road
        val cut = road.take(max + 1).substringBeforeLast(' ', missingDelimiterValue = "")
        return cut.ifEmpty { road.take(max) }.trimEnd(' ', ',', '-')
    }

    /** Contoh: "KIRI", atau "BUNDARAN KIRI" bila belokannya keluar dari bundaran ke kiri. */
    fun labelOf(direction: Type, roundabout: Boolean): String {
        if (!roundabout) return direction.shortLabel
        return when (direction) {
            Type.LEFT, Type.SLIGHT_LEFT -> "BUNDARAN KIRI"
            Type.RIGHT, Type.SLIGHT_RIGHT -> "BUNDARAN KANAN"
            Type.STRAIGHT -> "BUNDARAN LURUS"
            Type.U_TURN -> "BUNDARAN PUTAR"
            else -> direction.shortLabel
        }
    }

    private fun renderArt(type: Type, style: Style): String = when (style) {
        Style.BIG_ARROW -> BigArrow.render(type, block = "█", blank = "\u3000")
        Style.BIG_ARROW_EMOJI -> BigArrow.render(type, block = "⬜", blank = D)
        Style.COLORED_POSITIONED -> renderColoredPositioned(type)
        Style.WHITE_POSITIONED -> renderWhitePositioned(type)
        Style.CLEAN_EMOJI -> renderCleanEmoji(type)
        Style.BLOCK -> BigArrow.renderBlock(type, BigArrow.Filler.DOT_EDGE)
        Style.BLOCK_CLEAN -> BigArrow.renderBlock(type, BigArrow.Filler.SPACES)
        Style.BLOCK_DOTS -> BigArrow.renderBlock(type, BigArrow.Filler.DOTS)
        Style.LETTERS -> BigArrow.renderLetters(type)
    }

    private fun renderColoredPositioned(type: Type): String = when (type) {
        // Kiri: menempel ke sisi kiri
        Type.LEFT -> """
            ◀️🟨⬜⬜
            ${D}${D}${D}⬜
            ${D}${D}${D}⬜
            ${D}${D}${D}⬜
        """.trimIndent()

        // Kanan: digeser ke kanan
        Type.RIGHT -> """
            ${D}${D}⬜⬜🟨▶️
            ${D}${D}⬜
            ${D}${D}⬜
            ${D}${D}⬜
        """.trimIndent()

        // Putar balik: di tengah dengan aksen kuning
        Type.U_TURN -> """
            ${D}🟨🟨🟨
            ${D}⬜${D}🟨
            ${D}⬜${D}🔽
            ${D}⬜
        """.trimIndent()

        // Bundaran: di tengah dengan aksen kuning
        Type.ROUNDABOUT -> """
            ${D}${D}🔼
            ${D}🟨${D}🟨
            ${D}⬜${D}⬜
            ${D}${D}⬜
        """.trimIndent()

        // Lurus: di tengah dengan aksen kuning
        Type.STRAIGHT -> """
            ${D}${D}🔼
            ${D}🟨🟨🟨
            ${D}${D}⬜
            ${D}${D}⬜
        """.trimIndent()

        Type.SLIGHT_LEFT -> """
            ↖️🟨
            ${D}${D}⬜
            ${D}${D}${D}⬜
        """.trimIndent()

        Type.SLIGHT_RIGHT -> """
            ${D}${D}${D}🟨↗️
            ${D}${D}⬜
            ${D}⬜
        """.trimIndent()

        Type.DESTINATION -> """
            ${D}${D}🏁🟨
            ${D}${D}⬜
            ${D}${D}⬜
        """.trimIndent()

        Type.DEFAULT -> """
            ${D}${D}🧭
            ${D}${D}🟨
            ${D}${D}⬜
        """.trimIndent()
    }

    private fun renderWhitePositioned(type: Type): String = when (type) {
        Type.LEFT -> """
            ◀⬜⬜⬜
            ${D}${D}${D}⬜
            ${D}${D}${D}⬜
            ${D}${D}${D}⬜
        """.trimIndent()

        Type.RIGHT -> """
            ${D}${D}⬜⬜⬜▶
            ${D}${D}⬜
            ${D}${D}⬜
            ${D}${D}⬜
        """.trimIndent()

        Type.U_TURN -> """
            ${D}⬜⬜⬜
            ${D}⬜${D}⬜
            ${D}⬜${D}▼
            ${D}⬜
        """.trimIndent()

        Type.ROUNDABOUT -> """
            ${D}${D}▲
            ${D}⬜${D}⬜
            ${D}⬜${D}⬜
            ${D}${D}⬜
        """.trimIndent()

        Type.STRAIGHT -> """
            ${D}${D}▲
            ${D}⬜⬜⬜
            ${D}${D}⬜
            ${D}${D}⬜
        """.trimIndent()

        Type.SLIGHT_LEFT -> """
            ◤⬜
            ${D}${D}⬜
            ${D}${D}${D}⬜
        """.trimIndent()

        Type.SLIGHT_RIGHT -> """
            ${D}${D}${D}⬜◥
            ${D}${D}⬜
            ${D}⬜
        """.trimIndent()

        Type.DESTINATION -> """
            ${D}${D}🏁⬜
            ${D}${D}⬜
            ${D}${D}⬜
        """.trimIndent()

        Type.DEFAULT -> """
            ${D}${D}▲
            ${D}◀⬜▶
            ${D}${D}▼
        """.trimIndent()
    }

    private fun renderCleanEmoji(type: Type): String = when (type) {
        Type.LEFT -> "⬅️"
        Type.RIGHT -> "${D}${D}${D}${D}➡️"
        Type.U_TURN -> "${D}${D}⤵️"
        Type.ROUNDABOUT -> "${D}${D}🔄"
        Type.STRAIGHT -> "${D}${D}⬆️"
        Type.SLIGHT_LEFT -> "↖️"
        Type.SLIGHT_RIGHT -> "${D}${D}${D}${D}↗️"
        Type.DESTINATION -> "${D}${D}🏁"
        Type.DEFAULT -> "${D}${D}🧭"
    }
}
