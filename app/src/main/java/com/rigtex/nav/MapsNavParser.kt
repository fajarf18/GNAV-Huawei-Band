package com.rigtex.nav

/** Bagian notifikasi Google Maps yang diperlukan, sudah lepas dari kelas Android. */
data class MapsNotice(
    val title: String,
    val text: String = "",
    /** Teks pendek pada chip status bar (Android 16 ke atas). */
    val chip: String = "",
    /** Hasil baca ikon panah, atau null bila tidak ada / tidak dikenali. */
    val icon: ArrowIcon.Result? = null
)

/** Instruksi yang siap ditampilkan di Band. */
data class NavInstruction(
    val distance: String?,
    val distanceMeters: Int?,
    val direction: DirectionArt.Type,
    /** true bila belokan ini melewati bundaran; [direction] berisi arah keluarnya. */
    val roundabout: Boolean,
    val road: String
)

/**
 * Mengubah isi notifikasi navigasi Google Maps menjadi jarak, arah, dan nama jalan.
 *
 * Format yang dikenali:
 *  1. Klasik     : judul "200 m", teks "Jl. Sudirman menuju Jl. Thamrin", arah hanya di ikon
 *  2. Klasik lama: judul "200 m - Jl. Sudirman", teks "Rumah - tiba pukul 10.45", arah hanya di ikon
 *  3. Android 16 : judul "Belok kiri ke Jl. Sudirman", tanpa jarak
 */
object MapsNavParser {

    fun parse(notice: MapsNotice): NavInstruction? {
        val title = clean(notice.title)
        val text = clean(notice.text)
        if (title.isEmpty() && text.isEmpty()) return null

        // Jarak hanya diambil dari tempat yang pasti berarti "jarak ke belokan"
        val inTitle = DISTANCE.find(title)
        val inText = if (inTitle == null) LEADING_DISTANCE.find(text)?.groups?.get(1)?.value else null
        val inChip = clean(notice.chip).takeIf { inTitle == null && inText == null && DISTANCE.matches(it) }
        val distance = inTitle?.value ?: inText ?: inChip

        val titleRest = if (inTitle == null) title else withoutDistance(title, inTitle.value)
        val textRest = if (inText == null) text else withoutDistance(text, inText)

        val spoken = findInstruction(titleRest) ?: findInstruction(textRest)
        val icon = notice.icon
        val direction: DirectionArt.Type
        val roundabout: Boolean
        when {
            // 1. Perintah belok yang tertulis jelas dari Google paling bisa dipercaya
            spoken != null && spoken.roundabout -> {
                val exit = spoken.type ?: icon?.type
                roundabout = exit != null
                direction = exit ?: DirectionArt.Type.ROUNDABOUT
            }
            spoken?.type != null -> {
                direction = spoken.type
                roundabout = icon?.roundabout == true && icon.type == spoken.type
            }
            // 2. Ikon panah
            icon != null -> {
                direction = icon.type
                roundabout = icon.roundabout
            }
            // 3. "Menuju Jl. X" / "Lurus terus": baru dipakai bila tidak ada petunjuk belok sama sekali
            GO_AHEAD.containsMatchIn(titleRest) || GO_AHEAD.containsMatchIn(textRest) -> {
                direction = DirectionArt.Type.STRAIGHT
                roundabout = false
            }
            // 4. Kata kunci di mana pun dalam teks
            else -> {
                direction = DirectionArt.resolve("$titleRest $textRest")
                roundabout = false
            }
        }

        // Lewati notifikasi yang bukan instruksi belok
        if (distance == null && direction == DirectionArt.Type.DEFAULT) return null
        if (distance == null && WAITING.containsMatchIn(title)) return null

        return NavInstruction(
            distance = distance,
            distanceMeters = distance?.let(::metersOf),
            direction = direction,
            roundabout = roundabout,
            road = roadOf(titleRest, textRest, direction)
        )
    }

    /** Pesan sementara Google Maps, misalnya "Mencari GPS..." atau "Mengubah rute...". */
    private val WAITING = Regex(
        """^(?:mencari|memulai|menghitung|mengubah rute|menunggu|searching|starting|rerouting|recalculating|waiting)\b""",
        RegexOption.IGNORE_CASE
    )

    // region Jarak

    private const val NUMBER = """\d+(?:[.,]\d+)*"""
    private const val UNIT = """(?:km|m|mi|ft|yd)"""
    private val DISTANCE =
        Regex("""(?<![\p{L}\d.,])$NUMBER ?$UNIT(?![\p{L}\d])""", RegexOption.IGNORE_CASE)
    private val LEADING_DISTANCE =
        Regex("""^(?:(?:dalam|setelah|in|after) )?($NUMBER ?$UNIT)(?![\p{L}\d])""", RegexOption.IGNORE_CASE)
    private val DISTANCE_PARTS = Regex("""($NUMBER) ?($UNIT)""", RegexOption.IGNORE_CASE)
    private val THOUSANDS = Regex("""\d{1,3}(?:[.,]\d{3})+""")

    internal fun metersOf(distance: String): Int? {
        val match = DISTANCE_PARTS.matchEntire(distance.trim()) ?: return null
        val raw = match.groupValues[1]
        val number = if (THOUSANDS.matches(raw)) {
            raw.filter { it.isDigit() } // "1.200 m" = seribu dua ratus meter
        } else {
            raw.replace(',', '.')
        }
        val value = number.toDoubleOrNull() ?: return null
        val metersPerUnit = when (match.groupValues[2].lowercase()) {
            "km" -> 1000.0
            "mi" -> 1609.344
            "ft" -> 0.3048
            "yd" -> 0.9144
            else -> 1.0
        }
        return (value * metersPerUnit).toInt()
    }

    private fun withoutDistance(source: String, distance: String): String {
        val at = source.indexOf(distance)
        if (at < 0) return source
        val before = source.substring(0, at).replace(Regex("""\b(?:dalam|setelah|in|after) $""", RegexOption.IGNORE_CASE), "")
        val after = source.substring(at + distance.length)
        return "$before $after".trim(*SEPARATORS).replace("  ", " ")
    }

    // endregion

    // region Arah dari kalimat instruksi

    private class Spoken(val type: DirectionArt.Type?, val roundabout: Boolean)

    private fun rule(pattern: String, type: DirectionArt.Type) =
        Regex(pattern, RegexOption.IGNORE_CASE) to type

    private val ROUNDABOUT_PHRASE = Regex(
        """\b(?:di|pada|masuk|masuki|memasuki|lewati|melewati|at|enter|exit|through) """ +
            """(?:the |traffic )*(?:bundaran|roundabout|rotary|circle)\b""",
        RegexOption.IGNORE_CASE
    )

    /** Hanya kalimat perintah yang jelas, supaya nama jalan tidak terbaca sebagai arah. */
    private val INSTRUCTIONS = listOf(
        rule("""\bputar (?:balik|arah)\b|\bbalik arah\b|\bu-? ?turn\b""", DirectionArt.Type.U_TURN),
        rule(slight("kiri", "left"), DirectionArt.Type.SLIGHT_LEFT),
        rule(slight("kanan", "right"), DirectionArt.Type.SLIGHT_RIGHT),
        rule(turn("kiri", "left"), DirectionArt.Type.LEFT),
        rule(turn("kanan", "right"), DirectionArt.Type.RIGHT),
        rule(
            """\b(?:tiba|sampai) di\b|\bsudah (?:tiba|sampai)\b|\btujuan anda\b|\byou have arrived\b|""" +
                """\barriv(?:e|ing)\b|\byour destination\b""",
            DirectionArt.Type.DESTINATION
        )
    )

    /** Kalimat jalan terus. Lemah: nama jalan klasik pun bisa berbunyi "menuju Jl. X". */
    private val GO_AHEAD = Regex(
        """\blurus\b|\bjalan terus\b|\bstraight\b|""" +
            """^(?:terus|lanjut|lanjutkan|continue|head|towards?|ke arah|menuju|ambil arah)\b""",
        RegexOption.IGNORE_CASE
    )

    private fun slight(id: String, en: String) =
        """\bserong (?:ke )?$id\b|\b(?:sedikit|agak) (?:belok |serong )?(?:ke )?$id\b|""" +
            """\bbelok sedikit (?:ke )?$id\b|\btetap (?:di |ke )?(?:sebelah |lajur |jalur )?$id\b|""" +
            """\bambil (?:jalan |lajur |jalur |cabang |arah )?(?:di |ke )?(?:sebelah |yang )?$id\b|""" +
            """\b(?:slight|slightly|keep|bear|stay) $en\b"""

    private fun turn(id: String, en: String) =
        """\bbelok (?:tajam )?(?:ke )?$id\b|\b(?:turn|sharp) (?:sharp |sharply )?$en\b|\b$en turn\b"""

    /** Perintah pertama yang muncul dalam kalimat, atau null bila tidak ada perintah yang jelas. */
    private fun findInstruction(sentence: String): Spoken? {
        val first = firstCommand(sentence)
        val circle = ROUNDABOUT_PHRASE.find(sentence)
        if (circle == null || (first != null && first.first < circle.range.first)) {
            return first?.let { Spoken(it.second, roundabout = false) }
        }
        val rest = sentence.substring(circle.range.last + 1).trim(*SEPARATORS)
        val exit = firstCommand(rest)?.second
            ?: DirectionArt.Type.STRAIGHT.takeIf { GO_AHEAD.containsMatchIn(rest) }
        return Spoken(exit, roundabout = true)
    }

    private fun firstCommand(sentence: String): Pair<Int, DirectionArt.Type>? =
        INSTRUCTIONS
            .mapNotNull { (regex, type) -> regex.find(sentence)?.let { it.range.first to type } }
            .minByOrNull { it.first }

    // endregion

    // region Nama jalan

    // "ke Jl. X", "onto Main St" -> nama jalan; "ke kiri", "to turn right", "at the fork" bukan nama jalan
    private val STREET = Regex(
        """\b(?:ke arah|menuju ke|menuju|ke|di|onto|on|towards?|at|to) """ +
            """(?!(?:sebelah |the |lajur |jalur )*""" +
            """(?:kiri|kanan|left|right|bundaran|roundabout|tujuan|pertigaan|perempatan|persimpangan|simpang|""" +
            """fork|junction|intersection|turn|take|keep|make|merge|continue|stay|belok|ambil)\b)(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val NEXT_STREET = Regex(""" (?:menuju(?: ke)?|ke arah|towards?) .+$""", RegexOption.IGNORE_CASE)

    private fun roadOf(titleRest: String, textRest: String, direction: DirectionArt.Type): String {
        val main = titleRest.ifEmpty { textRest }
        if (direction == DirectionArt.Type.DESTINATION) return main

        // Kalimat instruksi: ambil nama jalannya saja, arahnya sudah tampil sebagai panah
        val command = findInstruction(main) != null
        val sentence = command || GO_AHEAD.containsMatchIn(main) || (titleRest.isNotEmpty() && textRest.isEmpty())
        if (sentence) {
            val street = STREET.find(main)?.groupValues?.get(1)
            if (street != null) return shorten(street)
            if (command) return if (titleRest.isNotEmpty()) shorten(textRest) else ""
        }
        return shorten(main)
    }

    /** "Jl. Sudirman menuju Jl. Thamrin" -> "Jl. Sudirman", supaya muat satu baris di Band. */
    private fun shorten(road: String): String = road.replace(NEXT_STREET, "").trim(*SEPARATORS)

    // endregion

    private val SEPARATORS = charArrayOf(' ', '-', '–', '—', '·', '•', '|', ',', ':')
    private val INVISIBLE = Regex("""[\u200B-\u200F\u202A-\u202E\u2060-\u2069\uFEFF]""")
    private val SPACES = Regex("""[\s\u00A0\u2007\u2009\u202F]+""")

    /** Merapikan spasi khusus dan karakter tak terlihat yang sering dipakai Google Maps. */
    private fun clean(source: String): String =
        source.replace(INVISIBLE, "").replace(SPACES, " ").trim()
}
