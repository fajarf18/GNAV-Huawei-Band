package com.rigtex.nav

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Membaca arah belok dari gambar ikon panah pada notifikasi Google Maps.
 *
 * Pada format notifikasi klasik, teks Google Maps hanya berisi jarak ("200 m") dan nama jalan.
 * Arah beloknya hanya ada di ikon besar. Objek ini mencari kepala panah pada ikon tersebut,
 * lalu menghitung ke mana kepala panah itu menunjuk.
 *
 * Sengaja tidak memakai kelas Android supaya bisa diuji di komputer biasa.
 */
object ArrowIcon {

    /** Ukuran bitmap (piksel) yang disarankan untuk dibaca. */
    const val SIZE = 48

    data class Result(
        val type: DirectionArt.Type,
        /** true jika panah melewati bundaran; [type] berisi arah keluarnya. */
        val roundabout: Boolean = false
    )

    // Sudut arah panah: 0 = atas, 90 = kanan, 180 = bawah, 270 = kiri
    private const val ANGLE_STEPS = 48
    private const val ANGLE_STEP_DEG = 360.0 / ANGLE_STEPS

    // Bukaan sayap kepala panah: 45 derajat (gaya Google) dan 36 derajat (kepala segitiga ramping)
    private val WING_ANGLES = doubleArrayOf(45.0, 36.0)

    // Jarak sampel dari ujung panah, relatif terhadap ukuran gambar
    private val RADII = doubleArrayOf(0.10, 0.14, 0.18, 0.22, 0.26, 0.30, 0.34)
    private val WING_LENGTHS = intArrayOf(4, 5, 6, 7) // jumlah RADII yang dipakai

    // Area di depan ujung panah yang harus kosong
    private val FRONT_ANGLES = doubleArrayOf(
        95.0, 110.0, 125.0, 140.0, 155.0, 170.0, 180.0,
        190.0, 205.0, 220.0, 235.0, 250.0, 265.0
    )

    // Pembanding kiri-kanan terhadap sumbu panah, untuk membedakan ujung panah dari sudut sayapnya
    private val MIRROR_RADII = doubleArrayOf(0.12, 0.196, 0.272, 0.348, 0.424, 0.50)
    private val MIRROR_ANGLES = doubleArrayOf(15.0, 30.0, 45.0, 60.0, 75.0, 90.0)

    // Titik di batang, di luar jangkauan sayap
    private val SHAFT_RADII = doubleArrayOf(0.42, 0.48)
    private val SHAFT_SPREAD = doubleArrayOf(-15.0, 0.0, 15.0)

    private const val MIN_BODY_SCORE = 0.86
    private const val MAX_FRONT_FILL = 0.12
    private const val MIN_SYMMETRY = 0.6
    private const val SYMMETRY_WEIGHT = 0.4
    private const val SHAFT_WEIGHT = 0.1

    // Skor minimum, dan selisih minimum terhadap kandidat ke arah lain.
    // Di bawah ini lebih baik menjawab "tidak tahu" daripada menunjukkan arah yang salah.
    private const val MIN_SCORE = 1.5
    private const val MIN_LEAD = 0.05

    // Jalur di depan ujung panah sampai tepi gambar harus nyaris kosong
    private const val MAX_PATH_AHEAD = 0.15

    // Ikon panah hanya terdiri dari beberapa bagian; gambar kotak-kotak punya jauh lebih banyak
    private const val MAX_PARTS = 6

    /** Mengembalikan arah belok, atau null bila gambar bukan panah yang dikenali. */
    fun read(argb: IntArray, size: Int): Result? {
        if (size < 16 || argb.size < size * size) return null

        val solid = foreground(argb, size, minAlpha = 128) ?: return null
        val box = boundsOf(solid, size) ?: return null
        if (box.longest < size * 0.3) return null

        // Bagian ikon yang digambar samar (sisa lingkaran bundaran) ikut dihitung di sini
        val faint = foreground(argb, size, minAlpha = 40) ?: solid
        val ring = findRing(faint, size, box.longest)
        if (ring == Ring.WITH_DOT) return Result(DirectionArt.Type.DESTINATION)
        if (countParts(solid, size) > MAX_PARTS) return null

        val head = findArrowHead(solid, size, box) ?: return null
        val type = typeOf(head, solid, size, box)
        // Gambar yang sama persis kiri-kanannya tidak mungkin berarti belok atau putar balik
        if (type != DirectionArt.Type.STRAIGHT && isMirrored(solid, size, box)) return null
        return Result(type, roundabout = ring == Ring.EMPTY)
    }

    /** Gambar 1-bit sebagai teks, dipakai pada "Data Maps terakhir" bila ikon tidak dikenali. */
    fun toText(argb: IntArray, size: Int, cells: Int = 24): String {
        val mask = foreground(argb, size, minAlpha = 128) ?: return "(kosong)"
        return buildString {
            for (cy in 0 until cells) {
                for (cx in 0 until cells) {
                    val x = (cx * size + size / 2) / cells
                    val y = (cy * size + size / 2) / cells
                    append(if (mask[y * size + x]) '#' else '.')
                }
                append('\n')
            }
        }
    }

    // region Memisahkan gambar panah dari latarnya

    private fun foreground(argb: IntArray, size: Int, minAlpha: Int): BooleanArray? {
        val total = size * size
        val opaque = BooleanArray(total) { (argb[it] ushr 24) >= minAlpha }
        val count = opaque.count { it }
        if (count == 0) return null
        if (count <= total * 0.6) return opaque

        // Ikon berlatar penuh: anggap warna terbanyak sebagai latar, sisanya sebagai gambar
        val histogram = IntArray(4096)
        for (i in 0 until total) if (opaque[i]) histogram[colorBin(argb[i])]++
        val backgroundBin = histogram.indices.maxByOrNull { histogram[it] } ?: return null
        val background = argb[(0 until total).first { opaque[it] && colorBin(argb[it]) == backgroundBin }]

        val drawn = BooleanArray(total) { opaque[it] && colorDistance(argb[it], background) > 90 }
        return if (drawn.count { it } >= total * 0.02) drawn else null
    }

    private fun colorBin(c: Int): Int =
        ((c shr 20) and 0xF shl 8) or ((c shr 12) and 0xF shl 4) or ((c shr 4) and 0xF)

    private fun colorDistance(a: Int, b: Int): Int = max(
        abs((a shr 16 and 0xFF) - (b shr 16 and 0xFF)),
        max(abs((a shr 8 and 0xFF) - (b shr 8 and 0xFF)), abs((a and 0xFF) - (b and 0xFF)))
    )

    private class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val longest = max(right - left, bottom - top) + 1
    }

    private fun boundsOf(mask: BooleanArray, size: Int): Box? {
        var left = size
        var top = size
        var right = -1
        var bottom = -1
        for (y in 0 until size) for (x in 0 until size) {
            if (!mask[y * size + x]) continue
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
        return if (right < 0) null else Box(left, top, right, bottom)
    }

    // endregion

    // region Mencari kepala panah

    private class Head(val x: Int, val y: Int, val angle: Double, val score: Double)

    /**
     * Ujung panah dikenali dari polanya: di belakangnya ada batang dan dua sayap,
     * sedangkan di depannya kosong. Semua titik dan arah dicoba, lalu diambil yang paling cocok.
     */
    private fun findArrowHead(mask: BooleanArray, size: Int, box: Box): Head? {
        val unit = box.longest.toDouble()
        fun offsets(angleDeg: Double, radii: DoubleArray): IntArray = IntArray(radii.size * 2) { i ->
            val r = radii[i / 2] * unit
            val a = angleDeg * PI / 180.0
            (if (i % 2 == 0) r * sin(a) else -r * cos(a)).roundToInt()
        }

        // Semua arah kelipatan 1 derajat dihitung sekali di awal
        val table = Array(360) { offsets(it.toDouble(), RADII) }
        val mirrorTable = Array(360) { offsets(it.toDouble(), MIRROR_RADII) }
        fun degree(angleDeg: Double) = ((angleDeg.roundToInt() % 360) + 360) % 360
        fun row(angleDeg: Double) = table[degree(angleDeg)]

        fun isOn(x: Int, y: Int) = x in 0 until size && y in 0 until size && mask[y * size + x]
        fun hits(row: IntArray, x: Int, y: Int, count: Int): Int {
            var n = 0
            for (k in 0 until count) if (isOn(x + row[2 * k], y + row[2 * k + 1])) n++
            return n
        }

        // Seberapa mirip sisi kiri dan kanan sumbu panah (1.0 = persis sama)
        fun symmetry(x: Int, y: Int, angle: Double): Double {
            var same = 0
            for (m in MIRROR_ANGLES) {
                val a = mirrorTable[degree(angle + 180.0 - m)]
                val b = mirrorTable[degree(angle + 180.0 + m)]
                for (k in MIRROR_RADII.indices) {
                    val onA = isOn(x + a[2 * k], y + a[2 * k + 1])
                    val onB = isOn(x + b[2 * k], y + b[2 * k + 1])
                    if (onA == onB) same++
                }
            }
            return same.toDouble() / (MIRROR_ANGLES.size * MIRROR_RADII.size)
        }

        // Batang panah berlanjut melewati kepala panah; dari sudut sayap tidak ada batang di belakangnya
        fun longShaft(x: Int, y: Int, angle: Double): Double {
            var found = 0
            for (radius in SHAFT_RADII) {
                val seen = SHAFT_SPREAD.any { spread ->
                    val a = (angle + 180.0 + spread) * PI / 180.0
                    isOn(x + (radius * unit * sin(a)).roundToInt(), y - (radius * unit * cos(a)).roundToInt())
                }
                if (seen) found++
            }
            return found.toDouble() / SHAFT_RADII.size
        }

        // Porsi jalur lurus di depan ujung panah yang masih terisi gambar
        fun pathAhead(x: Int, y: Int, angle: Double): Double {
            val dx = sin(angle * PI / 180.0)
            val dy = -cos(angle * PI / 180.0)
            var on = 0
            var total = 0
            var d = 0.16 * unit
            while (d <= unit) {
                for (side in -1..1) {
                    val offset = side * 0.08 * unit
                    val px = (x + dx * d - dy * offset).roundToInt()
                    val py = (y + dy * d + dx * offset).roundToInt()
                    if (px !in 0 until size || py !in 0 until size) continue
                    total++
                    if (mask[py * size + px]) on++
                }
                d += 1.0
            }
            return if (total == 0) 0.0 else on.toDouble() / total
        }

        // Kandidat terbaik untuk tiap arah
        val heads = arrayOfNulls<Head>(ANGLE_STEPS)
        for (step in 0 until ANGLE_STEPS) {
            val angle = step * ANGLE_STEP_DEG
            val shaft = row(angle + 180.0)
            val front = Array(FRONT_ANGLES.size) { row(angle + 180.0 + FRONT_ANGLES[it]) }
            var best: Head? = null
            for (wing in WING_ANGLES) {
                val wingA = row(angle + 180.0 - wing)
                val wingB = row(angle + 180.0 + wing)
                for (y in box.top..box.bottom) for (x in box.left..box.right) {
                    if (!mask[y * size + x]) continue
                    for (n in WING_LENGTHS) {
                        val a = hits(wingA, x, y, n)
                        val b = hits(wingB, x, y, n)
                        val s = hits(shaft, x, y, n)
                        val body = (a + b + s) / (3.0 * n)
                        if (body < MIN_BODY_SCORE) continue

                        var filled = 0
                        for (f in front) filled += hits(f, x, y, n)
                        val frontFill = filled / (n.toDouble() * front.size)
                        if (frontFill > MAX_FRONT_FILL) continue

                        // Sayap yang lebih panjang lebih meyakinkan daripada yang pendek
                        val base = body - 1.5 * frontFill + 0.03 * n
                        val current = best
                        if (current != null && base + SYMMETRY_WEIGHT + SHAFT_WEIGHT <= current.score) continue

                        val symmetry = symmetry(x, y, angle)
                        if (symmetry < MIN_SYMMETRY) continue
                        val score = base + SYMMETRY_WEIGHT * symmetry + SHAFT_WEIGHT * longShaft(x, y, angle)
                        if (current == null || score > current.score) best = Head(x, y, angle, score)
                    }
                }
            }
            heads[step] = best
        }

        val best = heads.filterNotNull().maxByOrNull { it.score } ?: return null
        if (best.score < MIN_SCORE) return null

        // Ragu-ragu bila ada kandidat lain ke arah berbeda yang hampir sama kuatnya
        val rival = heads.filterNotNull()
            .filter { angleBetween(it.angle, best.angle) > 50.0 }
            .maxOfOrNull { it.score }
        if (rival != null && best.score - rival < MIN_LEAD) return null
        if (pathAhead(best.x, best.y, best.angle) > MAX_PATH_AHEAD) return null
        return best
    }

    private fun angleBetween(a: Double, b: Double): Double {
        val d = abs(a - b) % 360.0
        return if (d > 180.0) 360.0 - d else d
    }

    private fun typeOf(head: Head, mask: BooleanArray, size: Int, box: Box): DirectionArt.Type {
        // -180..180, negatif = kiri
        val angle = if (head.angle > 180.0) head.angle - 360.0 else head.angle
        val turn = abs(angle)
        val toLeft = angle < 0
        return when {
            turn > 150.0 -> DirectionArt.Type.U_TURN
            turn > 67.0 -> if (toLeft) DirectionArt.Type.LEFT else DirectionArt.Type.RIGHT
            turn > 25.0 -> if (toLeft) DirectionArt.Type.SLIGHT_LEFT else DirectionArt.Type.SLIGHT_RIGHT
            else -> {
                // Panah ke atas: bandingkan posisi pangkal dan ujung ("tetap di kiri/kanan")
                val shift = head.x - tailX(mask, size, box)
                when {
                    shift < -0.15 * box.longest -> DirectionArt.Type.SLIGHT_LEFT
                    shift > 0.15 * box.longest -> DirectionArt.Type.SLIGHT_RIGHT
                    else -> DirectionArt.Type.STRAIGHT
                }
            }
        }
    }

    private fun isMirrored(mask: BooleanArray, size: Int, box: Box): Boolean {
        var same = 0
        var any = 0
        for (y in box.top..box.bottom) for (x in box.left..box.right) {
            val a = mask[y * size + x]
            val b = mask[y * size + (box.left + box.right - x)]
            if (a && b) same++
            if (a || b) any++
        }
        return same >= any * 0.85
    }

    private fun tailX(mask: BooleanArray, size: Int, box: Box): Double {
        val rows = max(1, (box.longest * 0.06).roundToInt())
        var sum = 0L
        var count = 0
        for (y in (box.bottom - rows + 1)..box.bottom) for (x in box.left..box.right) {
            if (mask[y * size + x]) {
                sum += x
                count++
            }
        }
        return if (count == 0) (box.left + box.right) / 2.0 else sum.toDouble() / count
    }

    // endregion

    // region Lingkaran: bundaran atau pin tujuan

    private enum class Ring { NONE, EMPTY, WITH_DOT }

    /** Menandai area yang saling tersambung dengan nomor yang sama. */
    private class Regions(private val mask: BooleanArray, private val size: Int) {
        val label = IntArray(size * size)
        var area = 0
            private set
        var touchesEdge = false
            private set
        private val stack = IntArray(size * size)

        /** Mengisi satu area mulai dari [start]; luasnya tersimpan di [area]. */
        fun fill(start: Int, id: Int) {
            val on = mask[start]
            var top = 0
            area = 0
            touchesEdge = false
            stack[top++] = start
            label[start] = id
            while (top > 0) {
                val p = stack[--top]
                val px = p % size
                val py = p / size
                area++
                if (px == 0 || py == 0 || px == size - 1 || py == size - 1) touchesEdge = true
                for (dir in 0 until 4) {
                    val nx = px + DX[dir]
                    val ny = py + DY[dir]
                    if (nx !in 0 until size || ny !in 0 until size) continue
                    val q = ny * size + nx
                    if (label[q] == 0 && mask[q] == on) {
                        label[q] = id
                        stack[top++] = q
                    }
                }
            }
        }
    }

    private fun countParts(mask: BooleanArray, size: Int): Int {
        val regions = Regions(mask, size)
        var parts = 0
        for (i in mask.indices) {
            if (!mask[i] || regions.label[i] != 0) continue
            regions.fill(i, id = 1)
            if (regions.area >= 4) parts++ // bintik kecil diabaikan
        }
        return parts
    }

    /** Lubang tertutup di gambar = lingkaran bundaran; bila ada titik di dalamnya = pin tujuan. */
    private fun findRing(mask: BooleanArray, size: Int, longest: Int): Ring {
        val regions = Regions(mask, size)
        val label = regions.label
        val minHole = 0.012 * longest * longest
        val holes = HashSet<Int>()
        var nextId = 1
        for (i in label.indices) {
            if (mask[i] || label[i] != 0) continue
            val id = nextId++
            regions.fill(i, id)
            if (!regions.touchesEdge && regions.area >= minHole) holes.add(id)
        }
        if (holes.isEmpty()) return Ring.NONE

        // Titik di dalam lubang: gambar yang seluruh sekelilingnya adalah lubang itu
        val minDot = 0.005 * longest * longest
        for (i in label.indices) {
            if (!mask[i] || label[i] != 0) continue
            val id = nextId++
            regions.fill(i, id)
            if (regions.area >= minDot && isInsideHole(label, id, size, holes)) return Ring.WITH_DOT
        }
        return Ring.EMPTY
    }

    private fun isInsideHole(label: IntArray, id: Int, size: Int, holes: Set<Int>): Boolean {
        for (y in 0 until size) for (x in 0 until size) {
            if (label[y * size + x] != id) continue
            for (dir in 0 until 4) {
                val nx = x + DX[dir]
                val ny = y + DY[dir]
                if (nx !in 0 until size || ny !in 0 until size) return false
                val other = label[ny * size + nx]
                if (other != id && other !in holes) return false
            }
        }
        return true
    }

    private val DX = intArrayOf(1, -1, 0, 0)
    private val DY = intArrayOf(0, 0, 1, -1)

    // endregion
}
