package com.rigtex.nav

/**
 * Panah besar dari blok putih dan segitiga, dengan ikon arah di depan judul.
 *
 * Pola: '.' = kosong, '#' = blok, a = ◢, b = ◣, c = ◥, d = ◤. Semua karakter dianggap selebar satu kotak.
 */
object BigArrow {

    private val PATTERNS = mapOf(
        DirectionArt.Type.STRAIGHT to listOf("..a#b", ".a###b", "...#", "...#"),
        DirectionArt.Type.LEFT to listOf("..a", ".a#", ".####", ".c#.#", "..c.#"),
        DirectionArt.Type.RIGHT to listOf("...b", "...#b", ".####", ".#.#d", ".#.d"),
        DirectionArt.Type.SLIGHT_LEFT to listOf(".###", ".##", ".#.#", "....#"),
        DirectionArt.Type.SLIGHT_RIGHT to listOf("..###", "...##", "..#.#", ".#"),
        // Indonesia berjalan di kiri, jadi putar balik ke kanan
        DirectionArt.Type.U_TURN to listOf(".####", ".#..#", ".#.c#d", ".#"),
        DirectionArt.Type.ROUNDABOUT to listOf("..a#b", "..#.#", "..c#d", "...#"),
        DirectionArt.Type.DESTINATION to listOf("..##b", "..##d", "..#", "..#"),
        DirectionArt.Type.DEFAULT to listOf("..ab", "..cd")
    )

    fun render(type: DirectionArt.Type, block: String, blank: String): String =
        draw(PATTERNS.getValue(type), block, blank)

    /** Tanpa kolom kosong di kiri, untuk layar 194 piksel (Band 6 sampai 10). Lebar paling banyak 5 kotak. */
    fun renderNarrow(type: DirectionArt.Type, block: String, blank: String): String {
        val rows = PATTERNS.getValue(type)
        val margin = rows.minOf { row -> row.indexOfFirst { it != '.' } }
        return draw(rows.map { it.drop(margin) }, block, blank)
    }

    /** Hanya karakter keyboard biasa, jadi tampil di Band mana pun. */
    fun renderLetters(type: DirectionArt.Type): String = when (type) {
        DirectionArt.Type.LEFT -> "<<<<<<\n<<<<<<"
        DirectionArt.Type.RIGHT -> ">>>>>>\n>>>>>>"
        DirectionArt.Type.STRAIGHT -> "^ ^ ^ ^\n^ ^ ^ ^"
        DirectionArt.Type.SLIGHT_LEFT -> "\\ \\ \\ \\\n<<<<<<"
        DirectionArt.Type.SLIGHT_RIGHT -> "/ / / /\n>>>>>>"
        DirectionArt.Type.U_TURN -> "U U U U\nU U U U"
        DirectionArt.Type.ROUNDABOUT -> "O O O O\nO O O O"
        DirectionArt.Type.DESTINATION -> "* * * *\n* * * *"
        DirectionArt.Type.DEFAULT -> "- - - -"
    }

    private fun draw(rows: List<String>, block: String, blank: String): String =
        rows.joinToString("\n") { row ->
            row.map { cell ->
                when (cell) {
                    '#' -> block
                    'a' -> "◢"
                    'b' -> "◣"
                    'c' -> "◥"
                    'd' -> "◤"
                    else -> blank
                }
            }.joinToString("")
        }

    /** Ikon kecil di depan judul, misalnya "⬆️ 200 m · LURUS". */
    fun titleIcon(type: DirectionArt.Type): String = when (type) {
        DirectionArt.Type.STRAIGHT -> "⬆️"
        DirectionArt.Type.LEFT -> "⬅️"
        DirectionArt.Type.RIGHT -> "➡️"
        DirectionArt.Type.SLIGHT_LEFT -> "↖️"
        DirectionArt.Type.SLIGHT_RIGHT -> "↗️"
        DirectionArt.Type.U_TURN -> "⤵️"
        DirectionArt.Type.ROUNDABOUT -> "🔄"
        DirectionArt.Type.DESTINATION -> "🏁"
        DirectionArt.Type.DEFAULT -> "🧭"
    }
}
