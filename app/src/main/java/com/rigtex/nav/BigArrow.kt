package com.rigtex.nav

/**
 * Panah besar dari blok putih dan segitiga, dengan ikon arah di depan judul.
 *
 * Pola: '.' = kosong, '#' = blok, a = ◢, b = ◣, c = ◥, d = ◤.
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

    /**
     * Panah untuk layar 194 piksel (Band 6 sampai 10), paling besar 6 baris x 6 kotak. Kotak kosong berturut-turut
     * paling banyak 2, supaya bentuknya tetap lurus walau lebar spasi di Band sedikit berbeda.
     */
    private val BLOCK_PATTERNS = mapOf(
        DirectionArt.Type.STRAIGHT to listOf("..ab", ".a##b", "a####b", "..##", "..##", "..##"),
        DirectionArt.Type.LEFT to listOf("..a#", ".a##", "a#####", "c#####", ".c##", "..c#"),
        DirectionArt.Type.RIGHT to listOf("..#b", "..##b", "#####b", "#####d", "..##d", "..#d"),
        DirectionArt.Type.SLIGHT_LEFT to listOf("####d", "###d", "####b", "#dc##b", "d..c##"),
        DirectionArt.Type.SLIGHT_RIGHT to listOf(".c####", "..c###", ".a####", "a##dc#", "##d..c"),
        DirectionArt.Type.U_TURN to listOf("a###b", "#..##", "#..##", "#.####", "#.c##d", "#..cd"),
        DirectionArt.Type.ROUNDABOUT to listOf(".a##b", "a#dc#b", "##..##", "c#ba#d", ".c##d", "..##"),
        DirectionArt.Type.DESTINATION to listOf("#####d", "####d", "####b", "#####b", "#", "#"),
        DirectionArt.Type.DEFAULT to listOf("..ab", ".a##b", ".c##d", "..cd")
    )

    /**
     * Cara membuat ruang kosong di Band 6 sampai 10. Di Band asli, spasi lebar (U+3000) dan kotak emoji hilang
     * tanpa menyisakan ruang, sehingga semua baris runtuh ke kiri. Karena itu dipakai spasi biasa atau titik:
     * satu kotak kira-kira selebar 4 spasi atau 5 titik.
     *
     * @param edge awal setiap baris, supaya spasi di kiri tidak dipangkas dan panah berada di tengah layar
     * @param cell pengganti satu kotak kosong
     */
    enum class Filler(val edge: String, val cell: String) {
        DOT_EDGE(".  ", "    "),
        SPACES("\u00A0  ", "    "),
        DOTS("...", ".....")
    }

    fun renderBlock(type: DirectionArt.Type, filler: Filler): String =
        draw(BLOCK_PATTERNS.getValue(type), block = "█", blank = filler.cell, edge = filler.edge)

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

    private fun draw(rows: List<String>, block: String, blank: String, edge: String = ""): String =
        rows.joinToString("\n") { row ->
            edge + row.map { cell ->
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
