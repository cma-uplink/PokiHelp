package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.cos
import kotlin.math.sin

/**
 * Stand-ins for Champions forms that have no sprite file (spec J §9, bug B2). When a Mega's gen5 file is missing, [SpriteSlot]
 * draws its base form's sprite ([baseOf]) with a [MegaBadge] in the bottom-right corner (controller ruling); only when the base
 * sprite fails too does it draw the crystal from [forId]. A real sprite file always wins, so a stand-in is replaced as soon
 * as the file exists.
 *
 * Each stand-in is an original type crystal, not a likeness of the form: a cluster of cut crystals on a stone, the main
 * crystal in the form's first type and the side shards in its second, so a tile never shows an empty box. It follows the
 * gen5 sprites' discipline: the 96x96 canvas, art kept inside the middle 60px (small slots crop the margin), a 1px dark
 * outline, a short shaded ramp per material and light from the top left.
 */
object OwnSprites {
    /** Sprite ids with no gen5 file on the sprite source (checked 2026-12-15 against every `champions.json` sprite id). */
    internal val TYPES: Map<String, List<String>> = mapOf(
        "barbaracle-mega" to listOf("Rock", "Fighting"),
        "darkrai-mega" to listOf("Dark"),
        "dragalge-mega" to listOf("Poison", "Dragon"),
        "eelektross-mega" to listOf("Electric"),
        "falinks-mega" to listOf("Fighting"),
        "magearna-mega" to listOf("Steel", "Fairy"),
        "magearna-originalmega" to listOf("Steel", "Fairy"),
        "malamar-mega" to listOf("Dark", "Psychic"),
        "pyroar-mega" to listOf("Fire", "Normal"),
        "raichu-megax" to listOf("Electric"),
        "raichu-megay" to listOf("Electric"),
        "scolipede-mega" to listOf("Bug", "Poison"),
        "scrafty-mega" to listOf("Dark", "Fighting"),
        "staraptor-mega" to listOf("Fighting", "Flying"),
        "zeraora-mega" to listOf("Electric"),
        "zygarde-mega" to listOf("Dragon", "Ground"),
    )

    /** The base form's sprite id for each missing Mega (all have gen5 files; four bases are not in the Champions data). */
    private val BASE_IDS: Map<String, String> = mapOf(
        "magearna-originalmega" to "magearna-original",
        "raichu-megax" to "raichu",
        "raichu-megay" to "raichu",
    )

    /** The sprite id to draw under the badge when [id]'s own file is missing, or null when [id] has no stand-in. */
    fun baseOf(id: String): String? = if (id in TYPES) BASE_IDS[id] ?: id.substringBeforeLast("-mega") else null

    /** Stand-in forms the data marks "upcoming": their stand-in also says [NOT_IN_CHAMPIONS] (owner ruling). */
    private val UPCOMING = setOf("darkrai-mega", "magearna-mega", "magearna-originalmega", "zeraora-mega", "zygarde-mega")
    const val NOT_IN_CHAMPIONS = "Not in Champions yet"

    /** True when [id]'s stand-in is for a form not in Champions yet. */
    fun notInChampions(id: String): Boolean = id in UPCOMING

    /** The badge's letter for a lettered Mega ("X" or "Y"), else null. */
    fun mark(id: String): String? = id.substringAfterLast("-mega", "").uppercase().takeIf { it == "X" || it == "Y" }

    private val cache = java.util.concurrent.ConcurrentHashMap<String, ImageVector>()

    /**
     * The drawn stand-in for the sprite id [id] (the id passed to SpriteSlot, e.g. "scrafty-mega"), or null when none is
     * drawn. The art is a [PixelArt.grid] vector on the gen5 sprite canvas (96x96 art px), so it scales like the real sprites.
     */
    fun forId(id: String): ImageVector? {
        val types = TYPES[id] ?: return null
        return cache.getOrPut(id) { VoxelArt.fromColours("own-$id", paint(id, types)) }
    }

    // ---- Palette ----

    internal const val N = 96
    private val INK = VoxelIcons.INK
    internal val GLINT = Color(0xFFFFFBEF)

    /** Crystal base colours per type: the type chip hues, a little brighter where the chip is muddy (Dark, Ghost). */
    private val BASE = mapOf(
        "normal" to 0xFFB4B1A6, "fire" to 0xFFF0472E, "water" to 0xFF2D83F2, "electric" to 0xFFFAC000,
        "grass" to 0xFF3FA129, "ice" to 0xFF3DCEF3, "fighting" to 0xFFFF8000, "poison" to 0xFF9C4AD6,
        "ground" to 0xFFB46A2C, "flying" to 0xFF81B9EF, "psychic" to 0xFFEF4179, "bug" to 0xFF9DAE1C,
        "rock" to 0xFFB8A96A, "ghost" to 0xFF8452A8, "dragon" to 0xFF5060E1, "dark" to 0xFF6A4A6A,
        "steel" to 0xFF7FB3C6, "fairy" to 0xFFEF70EF,
    )

    /** Five tones, lit to deep: [0] the glint-side face ... [4] the shadowed underside. */
    private fun ramp(type: String): List<Color> {
        val b = Color(BASE[type.lowercase()] ?: BASE.getValue("normal"))
        return listOf(lerp(b, Color.White, 0.62f), lerp(b, Color.White, 0.30f), b, lerp(b, INK, 0.34f), lerp(b, INK, 0.56f))
    }

    /** The stone the crystals grow from: a cool neutral slate, so every type colour reads against it. */
    private val STONE = listOf(Color(0xFFC9C6D6), Color(0xFF9C98AE), Color(0xFF726E87), Color(0xFF4E4A63), Color(0xFF34314A))

    // ---- Geometry ----

    private class P(val x: Double, val y: Double)

    /** One flat facet: a convex polygon filled with [tone] of [ramp]. */
    private class Facet(val poly: List<P>, val ramp: List<Color>, val tone: Int)

    /** One solid (a crystal or the stone): its facets, and its order (higher draws in front). */
    private class Solid(val facets: List<Facet>)

    private fun inside(poly: List<P>, x: Double, y: Double): Boolean {
        var sign = 0
        for (i in poly.indices) {
            val a = poly[i]; val b = poly[(i + 1) % poly.size]
            val c = (b.x - a.x) * (y - a.y) - (b.y - a.y) * (x - a.x)
            if (abs(c) > 1e-9) { val s = if (c > 0) 1 else -1; if (sign == 0) sign = s else if (s != sign) return false }
        }
        return true
    }

    /**
     * A six-sided crystal standing on ([bx], [by]), tilted [tilt] radians right of vertical, [len] long to its point, [w] half
     * wide, with a [tip]-long point. Seen face-on: three body faces (left lit, front, right shaded) under three point faces.
     */
    private fun crystal(bx: Double, by: Double, tilt: Double, len: Double, w: Double, tip: Double, ramp: List<Color>): Solid {
        val c = cos(tilt); val s = sin(tilt)
        fun at(u: Double, v: Double) = P(bx + u * c + v * s, by - v * c + u * s)
        val sh = len - tip
        val f = w * 0.38 // front face half width
        val apex = at(w * 0.08, len)
        return Solid(listOf(
            Facet(listOf(at(-w, 0.0), at(-f, 0.0), at(-f, sh), at(-w, sh)), ramp, 1),
            Facet(listOf(at(-f, 0.0), at(f, 0.0), at(f, sh), at(-f, sh)), ramp, 2),
            Facet(listOf(at(f, 0.0), at(w, 0.0), at(w, sh), at(f, sh)), ramp, 3),
            Facet(listOf(at(-w, sh), at(-f, sh), apex), ramp, 0),
            Facet(listOf(at(-f, sh), at(f, sh), apex), ramp, 1),
            Facet(listOf(at(f, sh), at(w, sh), apex), ramp, 2),
        ))
    }

    /** A low faceted stone centred on [cx], its top at [top] and its base on [base]. */
    private fun stone(cx: Double, top: Double, base: Double, half: Double): Solid {
        val mid = (top + base) / 2
        val ridge = top + (base - top) * 0.28
        return Solid(listOf(
            Facet(listOf(P(cx - half, base), P(cx - half * 0.86, mid), P(cx - half * 0.2, base)), STONE, 2),
            Facet(listOf(P(cx - half * 0.86, mid), P(cx - half * 0.5, ridge), P(cx - half * 0.2, base)), STONE, 1),
            Facet(listOf(P(cx - half * 0.5, ridge), P(cx + half * 0.15, top), P(cx + half * 0.35, base), P(cx - half * 0.2, base)), STONE, 1),
            Facet(listOf(P(cx - half * 0.5, ridge), P(cx - half * 0.1, top - 1), P(cx + half * 0.15, top)), STONE, 0),
            Facet(listOf(P(cx + half * 0.15, top), P(cx + half * 0.7, ridge + 1), P(cx + half * 0.35, base)), STONE, 2),
            Facet(listOf(P(cx + half * 0.7, ridge + 1), P(cx + half, base), P(cx + half * 0.35, base)), STONE, 3),
        ))
    }

    // ---- Painting ----

    /** The 96x96 colours (null = clear) of [id]'s stand-in: crystals in [types]' colours on a stone, outlined in ink. */
    internal fun paint(id: String, types: List<String>): List<List<Color?>> {
        val main = ramp(types[0])
        val side = ramp(types.getOrElse(1) { types[0] })
        // A stable variant per id, so same-type forms (Raichu X and Y) still differ: the shards swap sides, heights shift.
        // The faces keep their own lighting (lit left face), so the light stays at the top left either way.
        val v = id.fold(7) { h, ch -> h * 31 + ch.code } and 0xFFFF
        val m = if (v % 2 == 0) 1.0 else -1.0
        val cx = 48.0
        val ground = 79.0
        val lift = (v / 2 % 3) * 2.0
        val solids = listOf(
            crystal(cx + 9 * m, ground - 5, 0.42 * m, 34.0 + lift, 6.5, 9.0, side), // back shard
            crystal(cx - 1 * m, ground - 4, 0.10 * m, 54.0 - lift, 9.5, 14.0, main), // main crystal
            crystal(cx - 12 * m, ground - 3, -0.55 * m, 22.0 + lift / 2, 5.0, 7.0, side), // front shard
            stone(cx, ground - 11, ground, 22.0),
        )

        // Which solid and facet covers each pixel centre: the last (front-most) wins.
        val owner = Array(N) { y -> Array(N) { x ->
            var hit: Pair<Int, Facet>? = null
            solids.forEachIndexed { i, s -> s.facets.forEach { f -> if (inside(f.poly, x + 0.5, y + 0.5)) hit = i to f } }
            hit
        } }
        fun at(x: Int, y: Int) = if (x in 0 until N && y in 0 until N) owner[y][x] else null

        val out = List(N) { y -> MutableList<Color?>(N) { x ->
            val here = at(x, y)
            when {
                here == null -> null
                // A front solid is parted from the one behind by an ink line, drawn on the back one.
                listOf(at(x - 1, y), at(x + 1, y), at(x, y - 1), at(x, y + 1)).any { it != null && it.first > here.first } -> INK
                else -> shade(here.second, x, y, at(x, y - 1)?.second, at(x - 1, y)?.second)
            }
        } }
        // The silhouette's 1px ink outline.
        for (y in 0 until N) for (x in 0 until N) if (out[y][x] == null &&
            listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).any { (a, b) -> at(a, b) != null }) out[y][x] = INK
        // Glints: a soft streak down the main crystal's lit edge and two four-point sparkles off its shoulder.
        sparkle(out, (cx - 15 * m).toInt(), 30 + lift.toInt(), 2)
        sparkle(out, (cx + 17 * m).toInt(), 20 + lift.toInt(), 1)
        // A flat ground shadow under the stone, two rows, for the slot's lit tile.
        val shadow = INK.copy(alpha = 0.28f)
        for (x in (cx - 20).toInt()..(cx + 20).toInt()) if (out[ground.toInt() + 1][x] == null) out[ground.toInt() + 1][x] = shadow
        for (x in (cx - 14).toInt()..(cx + 14).toInt()) if (out[ground.toInt() + 2][x] == null) out[ground.toInt() + 2][x] = shadow
        return out
    }

    /** A facet pixel: its tone, with a lit rim where it meets the sky or another facet above or to its left. */
    private fun shade(f: Facet, x: Int, y: Int, above: Facet?, left: Facet?): Color {
        val lit = (above == null || left == null) && f.tone >= 1
        val ridge = above != null && above !== f && above.ramp === f.ramp && above.tone < f.tone
        return when {
            lit -> f.ramp[f.tone - 1]
            ridge && (x + y) % 2 == 0 -> f.ramp[maxOf(0, f.tone - 1)]
            else -> f.ramp[f.tone]
        }
    }

    /** A four-point star of [r] arm length centred on ([x], [y]), only over clear pixels or ink-free art. */
    private fun sparkle(out: List<MutableList<Color?>>, x: Int, y: Int, r: Int) {
        for (d in -r..r) for ((a, b) in listOf(x + d to y, x to y + d)) if (a in 0 until N && b in 0 until N) {
            if (out[b][a] == null || out[b][a] != INK) out[b][a] = if (abs(d) == r && r > 1) GLINT.copy(alpha = 0.7f) else GLINT
        }
        if (r > 1) out[y][x] = Color.White
    }

    // ---- The Mega badge ----

    /** Badge side in art px: a 16 grid, drawn at whole-number scales over the base sprite. */
    internal const val BADGE = 16

    /** An iridescent orb, lit from the top left: cream, pink, violet, deep violet, and a teal bounce light at the bottom right. */
    private val ORB = listOf(Color(0xFFFFF1FA), Color(0xFFF59BD8), Color(0xFFB85CF0), Color(0xFF6E3FC2), Color(0xFF3A2A8C))
    private val BOUNCE = Color(0xFF5FE0E6)

    /** 5x5 letters for the badge, '#' = on. */
    private val LETTERS = mapOf(
        "X" to listOf("#...#", ".#.#.", "..#..", ".#.#.", "#...#"),
        "Y" to listOf("#...#", ".#.#.", "..#..", "..#..", "..#.."),
    )

    private val badges = java.util.concurrent.ConcurrentHashMap<String, ImageVector>()

    /** The badge with [mark] ("X"/"Y") engraved, or a four-point sparkle when [mark] is null. Original art, not a game emblem. */
    fun badge(mark: String?): ImageVector = badges.getOrPut(mark ?: "") { VoxelArt.fromColours("mega-badge-${mark ?: "plain"}", paintBadge(mark)) }

    internal fun paintBadge(mark: String?): List<List<Color?>> {
        val c = 7.5; val r = 6.6
        fun inOrb(x: Int, y: Int) = hypot(x - c, y - c) <= r
        val glyph = LETTERS[mark]
        // The symbol sits one pixel left and up of centre, so its ink shadow (one down and right) stays centred.
        fun sym(x: Int, y: Int): Boolean = if (glyph != null) {
            val gx = x - 5; val gy = y - 5
            gy in 0..4 && gx in 0..4 && glyph[gy][gx] == '#'
        } else (x == 7 && y in 4..10) || (y == 7 && x in 4..10) || (x in 6..8 && y in 6..8)
        return List(BADGE) { y ->
            List(BADGE) { x ->
                val dx = x - c; val dy = y - c
                when {
                    inOrb(x, y) && sym(x, y) -> ORB[0]
                    inOrb(x, y) && sym(x - 1, y - 1) -> ORB[4]
                    inOrb(x, y) -> {
                        val lit = -(dx + dy) / (2 * r) // +0.7 at the top left, -0.7 at the bottom right
                        val rim = hypot(dx, dy) > r - 1.4
                        when {
                            hypot(dx + 3.0, dy + 3.0) <= 1.3 -> ORB[0] // catch-light
                            rim && dx + dy > 4.0 -> BOUNCE
                            lit > 0.32 -> ORB[1]
                            lit > -0.12 -> ORB[2]
                            lit > -0.5 -> ORB[3]
                            else -> ORB[4]
                        }
                    }
                    listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).any { (a, b) -> inOrb(a, b) } -> INK
                    else -> null
                }
            }
        }
    }
}

/**
 * The Mega badge for the sprite id [id] (with its X/Y letter), drawn at the largest whole-number scale of its 16 grid that
 * fits [size]. Decorative: the slot's contentDescription already names the Mega.
 */
@Composable
fun MegaBadge(id: String, size: Dp, modifier: Modifier = Modifier) =
    PixelImage(OwnSprites.badge(OwnSprites.mark(id)), size, null, modifier)
