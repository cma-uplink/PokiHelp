package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.PixelIconsHd.inPolygon
import app.pokihelp.core.designsystem.art.VoxelIcons.Ramp
import app.pokihelp.core.designsystem.pokiTypeColors
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * HD item art (pickers spec §1): 32x32, lit from the top left, 1px ink outline, like [PixelIconsHd]. Item art has no small
 * twin, so [PixelImage] draws it as is, at whole-number scales. Families share one drawing tinted per item; the competitive
 * staples have their own; anything else gets [FALLBACK].
 */
object ItemIcons {
    /** Neutral item bag for ids with no art (future items): never blank. */
    val FALLBACK: ImageVector by lazy { bag() }

    private val cache = ConcurrentHashMap<String, ImageVector>()

    /**
     * Art for item [id]. [megaTypes] is non-null only for a Mega Stone: the Mega form's types, looked up in the id set built from
     * species.megaItem (Z stones included), so the stone takes their colours. The name never decides it.
     */
    fun forItem(id: String, megaTypes: List<String>? = null): ImageVector {
        if (megaTypes != null) return cache.getOrPut("$id:$megaTypes") { megaStone(megaTypes, z = isZStone(id)) }
        return cache.getOrPut(id) { draw(id) ?: FALLBACK }
    }

    /** A known Mega Stone that is a Z stone (Absolite Z...): only the gold star depends on it (pinned to the Mega-Z forms by the tests). */
    fun isZStone(stoneId: String): Boolean = stoneId.endsWith("itez")

    /** The 18 type boosters (Charcoal, Mystic Water...). */
    val BOOSTER_IDS: Set<String> get() = BOOSTERS.keys

    private val RESIST = mapOf(
        "occa" to "fire", "passho" to "water", "wacan" to "electric", "rindo" to "grass", "yache" to "ice",
        "chople" to "fighting", "kebia" to "poison", "shuca" to "ground", "coba" to "flying", "payapa" to "psychic",
        "tanga" to "bug", "charti" to "rock", "kasib" to "ghost", "haban" to "dragon", "colbur" to "dark",
        "babiri" to "steel", "chilan" to "normal", "roseli" to "fairy",
    )
    private val BOOSTERS = mapOf(
        "charcoal" to "fire", "mysticwater" to "water", "magnet" to "electric", "miracleseed" to "grass",
        "nevermeltice" to "ice", "blackbelt" to "fighting", "poisonbarb" to "poison", "softsand" to "ground",
        "sharpbeak" to "flying", "twistedspoon" to "psychic", "silverpowder" to "bug", "hardstone" to "rock",
        "spelltag" to "ghost", "dragonfang" to "dragon", "blackglasses" to "dark", "metalcoat" to "steel",
        "silkscarf" to "normal", "fairyfeather" to "fairy",
    )

    // Fixed ramps (h, m, l) for items that are not a type colour.
    private fun ramp(h: Long, m: Long, l: Long) = Ramp(Color(h), Color(m), Color(l))
    private val LEAF = ramp(0xFF8BD67A, 0xFF3F9E3A, 0xFF2A6B27)
    private val PINK = ramp(0xFFFFC8E0, 0xFFFF8DBE, 0xFFD0588E)
    private val PALE_YELLOW = ramp(0xFFFFF6B0, 0xFFF2DE5C, 0xFFC2A92A)
    private val CORAL = ramp(0xFFFFB8A8, 0xFFFF7A6B, 0xFFC84A3E)
    private val CRIMSON = ramp(0xFFFF8A9A, 0xFFD8304A, 0xFF8E1A2C)
    private val DARK = ramp(0xFF6B7090, 0xFF3D4260, 0xFF25283C)
    private val IRON = ramp(0xFF9AA0B4, 0xFF5A6074, 0xFF33374A)
    private val GLASS = ramp(0xFFE6F6FF, 0xFF9CD4F0, 0xFF5FA6CC)
    private val CLAY = ramp(0xFFF4E6E0, 0xFFD9C2B8, 0xFFA88F86)
    private val SHELL = ramp(0xFFFFF0E8, 0xFFF6C9B8, 0xFFC98F7E)
    private val ROOT = ramp(0xFFF2D3A0, 0xFFD2A067, 0xFF9A6A38)
    private val HUSK = ramp(0xFFFFF6C8, 0xFFEED98A, 0xFFBFA555)
    private val STONE = ramp(0xFFD9D4C4, 0xFFA8A190, 0xFF74705F)
    private val POWDER = ramp(0xFFFFFFFF, 0xFFF0EBD8, 0xFFC8C0A0)
    private val BAG = ramp(0xFFE8C48E, 0xFFC4955A, 0xFF8A6234)
    private val GLINT = Color.White
    // Pulled away from look-alikes of the same shape (tests: lookAlikeTintsAreFarApart).
    private val CHERRY = ramp(0xFFD8566C, 0xFF880F24, 0xFF4E0712) // Cheri, off Occa's fire red
    private val PEACH_PINK = ramp(0xFFFFEAF2, 0xFFFFC8DA, 0xFFDC8AA6) // Pecha, off Roseli's fairy pink
    private val NAVY = ramp(0xFF6F86D8, 0xFF1C348C, 0xFF0E1C58) // Oran, off Passho and Coba
    private val LAVENDER = ramp(0xFFE2D2FC, 0xFFAA82E6, 0xFF7550B4) // Chesto, off Haban's dragon blue
    private val MIST = ramp(0xFFFFF0FA, 0xFFFFC0E8, 0xFFD886BC) // Misty Seed and terrain, off Psychic Seed
    private val SILK = ramp(0xFFFFFFFF, 0xFFEDE8DA, 0xFFB0A991) // Silk Scarf, off Hard Stone and Metal Coat
    private val JET = ramp(0xFF6C6878, 0xFF2A2833, 0xFF16151C) // Black Glasses, off Spell Tag
    private val BOOSTER_TINTS = mapOf("silkscarf" to SILK, "blackglasses" to JET)

    private val STATUS_BERRIES = mapOf(
        "cheri" to CHERRY, "chesto" to LAVENDER, "pecha" to PEACH_PINK, "rawst" to VoxelIcons.TEAL,
        "aspear" to PALE_YELLOW, "persim" to CORAL, "lum" to VoxelIcons.GREEN, "sitrus" to VoxelIcons.GOLD,
        "oran" to NAVY, "leppa" to VoxelIcons.ORANGE,
    )

    /** A type's chip colour (shared by both themes) as a ramp: lighter towards white, darker towards black. */
    private fun typeRamp(type: String): Ramp =
        pokiTypeColors(dark = false)[type].chip.let { Ramp(lerp(it, Color.White, 0.45f), it, lerp(it, Color.Black, 0.35f)) }

    private fun draw(id: String): ImageVector? {
        if (id.endsWith("berry")) {
            val kind = id.removeSuffix("berry")
            return berry(id, RESIST[kind]?.let(::typeRamp) ?: STATUS_BERRIES[kind] ?: return null)
        }
        if (id == "magnet") return magnet() // a booster with its own drawing: a horseshoe magnet reads better than a charm
        BOOSTERS[id]?.let { return booster(id, BOOSTER_TINTS[id] ?: typeRamp(it)) }
        return when (id) {
            "electricseed" -> seed(id, typeRamp("electric"))
            "grassyseed" -> seed(id, typeRamp("grass"))
            "mistyseed" -> seed(id, MIST)
            "psychicseed" -> seed(id, typeRamp("psychic"))
            "damprock" -> rock(id, typeRamp("water"))
            "heatrock" -> rock(id, typeRamp("fire"))
            "icyrock" -> rock(id, typeRamp("ice"))
            "smoothrock" -> rock(id, typeRamp("rock"))
            "lifeorb" -> orb(id, CRIMSON)
            "flameorb" -> orb(id, VoxelIcons.ORANGE)
            "toxicorb" -> orb(id, typeRamp("poison"))
            "adrenalineorb" -> orb(id, VoxelIcons.TEAL)
            "mentalherb" -> herb(id, PINK)
            "whiteherb" -> herb(id, VoxelIcons.CREAM)
            "mirrorherb" -> herb(id, VoxelIcons.STEEL)
            "normalgem" -> gem(id, typeRamp("normal"))
            else -> STAPLES[id]?.invoke()
        }
    }

    // ---- Painter ----------------------------------------------------------------------------------------------------

    /**
     * One part of an icon, on the 32 grid: [px] gives a [Ramp] (lit by its own edges, like [PixelIconsHd.colourise]), a flat
     * [Color], or null for clear. Later layers sit on earlier ones; a [seam] layer is parted from what lies under it by ink.
     */
    private class Layer(val seam: Boolean, val px: (Int, Int) -> Any?)

    private fun layer(seam: Boolean = false, px: (Int, Int) -> Any?) = Layer(seam, px)

    /** Composites [layers] and rings the whole shape with 1px of ink. Content must stay within 2..29 so the ink fits. */
    private fun art(name: String, vararg layers: Layer): ImageVector {
        val n = PixelArt.ICON_GRID
        val top = Array(n) { y -> IntArray(n) { x -> layers.indices.lastOrNull { layers[it].px(x, y) != null } ?: -1 } }
        val value = Array(n) { y -> Array(n) { x -> top[y][x].let { if (it < 0) null else layers[it].px(x, y) } } }
        fun at(x: Int, y: Int) = if (x in 0 until n && y in 0 until n) top[y][x] else -1
        val sides = listOf(0 to -1, -1 to 0, 0 to 1, 1 to 0)
        val colours = Array(n) { y ->
            Array(n) { x ->
                val li = top[y][x]
                fun same(a: Int, b: Int) = at(a, b) == li && value[b][a] === value[y][x]
                when {
                    li < 0 -> if (sides.any { (dx, dy) -> at(x + dx, y + dy) >= 0 }) VoxelIcons.INK else null
                    sides.any { (dx, dy) -> at(x + dx, y + dy).let { it > li && layers[it].seam } } -> VoxelIcons.INK
                    else -> when (val v = value[y][x]) {
                        is Color -> v
                        is Ramp -> if (!same(x, y - 1) || !same(x - 1, y)) v.h else if (!same(x, y + 1) || !same(x + 1, y)) v.l else v.m
                        else -> error("$name: a layer gave $v")
                    }
                }
            }
        }
        for (y in 0 until n) for (x in 0 until n) {
            require(top[y][x] < 0 || (x in 2..n - 3 && y in 2..n - 3)) { "$name: art at ($x, $y) leaves no room for the outline" }
        }
        val chars = HashMap<Color, Char>()
        val rows = colours.map { row -> String(CharArray(n) { x -> row[x]?.let { c -> chars.getOrPut(c) { 'A' + chars.size } } ?: '.' }) }
        return PixelArt.grid("item-$name", rows, chars.entries.associate { (c, ch) -> ch to c })
    }

    /** A ball lit from the top left and front: light cap, mid body, dark crescent at the bottom right. Null outside. */
    private fun ball(x: Int, y: Int, cx: Double, cy: Double, r: Double, ramp: Ramp): Color? {
        val dx = (x - cx) / r; val dy = (y - cy) / r
        val d2 = dx * dx + dy * dy
        if (d2 > 1) return null
        val lit = -0.5 * dx - 0.5 * dy + 0.707 * sqrt(1 - d2)
        return if (lit > 0.92) ramp.h else if (lit < 0.3) ramp.l else ramp.m // tune: cap and crescent size
    }

    private fun ell(x: Int, y: Int, cx: Double, cy: Double, rx: Double, ry: Double) = ((x - cx) / rx).pow(2) + ((y - cy) / ry).pow(2) <= 1

    /** Within [w] / 2 of the segment ([ax], [ay])-([bx], [by]). */
    private fun near(x: Int, y: Int, ax: Double, ay: Double, bx: Double, by: Double, w: Double): Boolean {
        val vx = bx - ax; val vy = by - ay
        val t = (((x - ax) * vx + (y - ay) * vy) / (vx * vx + vy * vy)).coerceIn(0.0, 1.0)
        return hypot(x - ax - t * vx, y - ay - t * vy) <= w / 2
    }

    private fun poly(x: Int, y: Int, vararg pts: Pair<Double, Double>) = inPolygon(pts.toList(), x.toDouble(), y.toDouble())

    // ---- Families ---------------------------------------------------------------------------------------------------

    /** Round stone with a two-colour swirl in the Mega form's type colours (one type: a light and a dark of it), a glint, and a gold star for Z stones. */
    private fun megaStone(types: List<String>, z: Boolean): ImageVector {
        val (a, b) = when (types.size) {
            0 -> VoxelIcons.CREAM to VoxelIcons.PURPLE
            1 -> typeRamp(types[0]).let { Ramp(lerp(it.h, Color.White, 0.5f), it.h, it.m) to it }
            else -> typeRamp(types[0]) to typeRamp(types[1])
        }
        val star = PixelIconsHd.starMask(11)
        return art(
            "mega${if (z) "-z" else ""}-${types.joinToString("-")}",
            layer { x, y ->
                val dx = x - 15.5; val dy = y - 15.5
                val r = hypot(dx, dy)
                when {
                    r > 13.6 -> null
                    hypot(x - 10.0, y - 10.0) <= 1.5 -> GLINT
                    else -> ball(x, y, 15.5, 15.5, 13.6, if (sin(atan2(dy, dx) + r * 0.2) >= 0) a else b) // tune: swirl twist
                }
            },
            layer(seam = true) { x, y -> if (z && x in 19..29 && y in 19..29 && star(x - 19, y - 19)) VoxelIcons.GOLD else null },
        )
    }

    /** Round berry with a glint, a stem and two leaves. */
    private fun berry(name: String, body: Ramp) = art(
        name,
        layer { x, y -> if (hypot(x - 11.0, y - 13.0) <= 1.5 && ell(x, y, 15.5, 18.0, 11.5, 11.5)) GLINT else ball(x, y, 15.5, 18.0, 11.5, body) },
        layer(seam = true) { x, y ->
            when {
                x in 15..16 && y in 2..8 -> VoxelIcons.BROWN
                ell(x, y, 10.0, 5.5 + (x - 10.0) * 0.25, 5.5, 2.6) || ell(x, y, 21.0, 5.5 - (x - 21.0) * 0.25, 5.5, 2.6) -> LEAF
                else -> null
            }
        },
    )

    /** Almond seed with a groove down the middle. */
    private fun seed(name: String, r: Ramp) = art(name, layer { x, y ->
        val t = (y - 3.0) / 26.0
        val k = 0.62 // where the seed is widest
        val half = if (t < 0 || t > 1) -1.0 else if (t <= k) 9.5 * (t / k).pow(0.7) else 9.5 * sqrt(1 - ((t - k) / (1 - k)).pow(2))
        when {
            abs(x - 15.5) > half -> null
            x in 15..16 && y in 9..25 -> r.l
            else -> r
        }
    })

    /** Faceted rock: a light top face, a mid left face and a dark right face. */
    private fun rock(name: String, r: Ramp) = art(name, layer { x, y ->
        when {
            !poly(x, y, 3.0 to 14.0, 10.0 to 5.0, 21.0 to 3.5, 29.0 to 11.0, 29.0 to 21.0, 21.0 to 29.5, 8.0 to 29.0, 2.5 to 21.0) -> null
            poly(x, y, 3.0 to 14.0, 10.0 to 5.0, 21.0 to 3.5, 29.0 to 11.0, 19.0 to 14.5, 11.0 to 16.5) -> r.h
            x < 19 - (y - 14) * 0.15 -> r.m
            else -> r.l
        }
    })

    /** Glowing orb: a ball with a bright core and a glint. */
    private fun orb(name: String, r: Ramp) = art(name, layer { x, y ->
        when {
            hypot(x - 15.5, y - 15.5) > 13.6 -> null
            hypot(x - 9.5, y - 9.5) <= 1.5 -> GLINT
            hypot(x - 14.0, y - 14.0) <= 5.5 -> lerp(r.h, Color.White, 0.4f)
            else -> ball(x, y, 15.5, 15.5, 13.6, r)
        }
    })

    /** Sprig of three leaves on a short stem, the middle leaf in front. */
    private fun herb(name: String, r: Ramp): ImageVector {
        fun leaf(x: Int, y: Int, deg: Double): Boolean {
            val a = Math.toRadians(deg)
            val ux = sin(a); val uy = -cos(a)
            val cx = 15.5 + ux * 9.0; val cy = 25.0 + uy * 9.0
            val u = (x - cx) * ux + (y - cy) * uy; val v = -(x - cx) * uy + (y - cy) * ux
            return (u / 8.5).pow(2) + (v / 4.2).pow(2) <= 1
        }
        return art(
            name,
            layer { x, y -> if (x in 15..16 && y in 23..29) LEAF else if (leaf(x, y, -42.0) || leaf(x, y, 42.0)) r else null },
            layer(seam = true) { x, y -> if (leaf(x, y, 0.0)) (if (x in 15..16 && y in 9..22) r.l else r) else null },
        )
    }

    /** Cut gem: a crown with a light table over a pavilion that comes to a point. */
    private fun gem(name: String, r: Ramp) = art(name, layer { x, y ->
        val dx = x - 15.5
        when {
            y in 6..12 && abs(dx) <= 8.0 + (y - 6) * 0.95 -> if (abs(dx) <= 4.5 && y <= 11) r.h else r.m
            y in 13..28 && abs(dx) <= 13.7 * (28.5 - y) / 15.5 -> if (dx < -0.5) r.m else r.l
            else -> null
        }
    })

    /** Type booster charm: a hexagon token with a raised inner hexagon, hung from a ring. */
    private fun booster(name: String, r: Ramp): ImageVector {
        fun hex(x: Int, y: Int, rad: Double): Boolean {
            val dx = abs(x - 15.5); val dy = abs(y - 18.5)
            return dx <= rad * 0.87 && dx * 0.577 + dy <= rad
        }
        return art(
            name,
            layer { x, y -> if (hypot(x - 15.5, y - 6.0) in 2.0..4.4) r.l else null },
            layer { x, y -> if (hex(x, y, 11.5)) r else null },
            layer { x, y -> if (hex(x, y, 6.0)) VoxelIcons.CREAM.h.takeIf { y <= 15 && x <= 13 } ?: r.h else null },
        )
    }

    private fun bag() = art(
        "bag",
        layer { x, y ->
            when {
                ell(x, y, 15.5, 20.5, 12.0, 9.0) -> BAG
                y in 10..12 && abs(x - 15.5) <= 3.5 -> BAG
                y in 3..9 && abs(x - 15.5) <= 2.5 + (9 - y) * 0.9 -> BAG
                else -> null
            }
        },
        layer(seam = true) { x, y -> if (y in 10..11 && abs(x - 15.5) <= 5.5) VoxelIcons.RED else null },
    )

    /** Horseshoe magnet: a red arch with silver pole tips, opening downward. */
    private fun magnet() = art(
        "magnet",
        layer { x, y ->
            val d = hypot(x - 15.5, y - 14.0)
            val arch = y <= 14 && d in 5.5..12.5
            val leg = y in 15..28 && (x in 3..10 || x in 21..28)
            if (arch || leg) VoxelIcons.RED else null
        },
        layer(seam = true) { x, y -> if (y in 23..28 && (x in 3..10 || x in 21..28)) VoxelIcons.STEEL else null },
    )

    // ---- Staples ----------------------------------------------------------------------------------------------------

    private val STAPLES: Map<String, () -> ImageVector> = mapOf(
        "choiceband" to {
            art(
                "choiceband",
                layer { x, y -> if (ell(x, y, 14.5, 12.0, 12.5, 8.0) && !ell(x, y, 14.5, 11.0, 8.5, 4.0)) VoxelIcons.RED else null },
                layer(seam = true) { x, y ->
                    val knot = x in 18..23 && y in 16..21
                    val tails = y in 21..29 && (abs(x - (19.0 + (y - 21) * 0.1)) <= 1.5 || abs(x - (23.0 + (y - 21) * 0.5)) <= 1.5)
                    if (knot || tails) VoxelIcons.RED else null
                },
            )
        },
        "choicescarf" to {
            fun stripe(y: Int) = if ((y - 13) % 6 < 3) VoxelIcons.TEAL else VoxelIcons.CREAM
            art(
                "choicescarf",
                layer { x, y -> if (ell(x, y, 15.5, 8.5, 12.5, 6.5) && !ell(x, y, 15.5, 7.5, 8.5, 3.0)) VoxelIcons.TEAL else null },
                layer(seam = true) { x, y -> if ((x in 10..15 && y in 12..29) || (x in 18..23 && y in 12..25)) stripe(y) else null },
            )
        },
        "choicespecs" to { glasses("choicespecs", DARK) { x, y, cx -> (abs(x - cx) <= 5.5 && abs(y - 15.5) <= 5.5) to (abs(x - cx) <= 3.5 && abs(y - 15.5) <= 3.5) } },
        "wiseglasses" to { glasses("wiseglasses", VoxelIcons.GOLD) { x, y, cx -> hypot(x - cx, y - 15.5).let { (it <= 6.4) to (it <= 4.4) } } },
        "leftovers" to {
            art(
                "leftovers",
                layer { x, y ->
                    val bite = hypot(x - 28.5, y - 17.0)
                    when {
                        bite <= 6.5 -> null
                        bite <= 8.5 && ell(x, y, 15.5, 18.0, 11.0, 11.0) -> VoxelIcons.CREAM
                        hypot(x - 11.0, y - 13.0) <= 1.5 -> GLINT
                        else -> ball(x, y, 15.5, 18.0, 11.0, VoxelIcons.RED)
                    }
                },
                layer(seam = true) { x, y ->
                    when {
                        x in 15..16 && y in 3..8 -> VoxelIcons.BROWN
                        ell(x, y, 20.5, 5.0 - (x - 20.5) * 0.3, 4.0, 2.0) -> LEAF
                        else -> null
                    }
                },
            )
        },
        "assaultvest" to {
            art("assaultvest", layer { x, y ->
                val body = x in 5..26 && y in 5..29
                val armhole = ell(x, y, 3.5, 9.0, 3.5, 7.0) || ell(x, y, 27.5, 9.0, 3.5, 7.0)
                val neck = y < 18 && abs(x - 15.5) < (18 - y) * 0.45
                when {
                    !body || armhole || neck -> null
                    x in 15..16 && y >= 18 -> VoxelIcons.GOLD.l
                    y in 22..23 && (x in 8..12 || x in 19..23) -> VoxelIcons.PURPLE.l
                    else -> VoxelIcons.PURPLE
                }
            })
        },
        "focussash" to {
            art(
                "focussash",
                layer { x, y ->
                    val loops = poly(x, y, 15.5 to 11.5, 3.0 to 4.0, 2.5 to 18.0) || poly(x, y, 15.5 to 11.5, 28.0 to 4.0, 28.5 to 18.0)
                    val tails = near(x, y, 14.0, 13.0, 8.5, 27.0, 5.0) || near(x, y, 17.0, 13.0, 22.5, 27.0, 5.0)
                    if (loops || tails) PINK else null
                },
                layer(seam = true) { x, y -> if (abs(x - 15.5) <= 3.0 && abs(y - 11.5) <= 3.5) PINK else null },
            )
        },
        "focusband" to {
            art(
                "focusband",
                layer { x, y -> if (ell(x, y, 15.5, 13.0, 13.0, 8.0) && !ell(x, y, 15.5, 11.5, 10.0, 4.5)) VoxelIcons.CREAM else null },
                layer(seam = true) { x, y ->
                    when {
                        hypot(x - 15.5, y - 18.0) <= 3.6 -> VoxelIcons.RED
                        y in 20..29 && (abs(x - (24.0 + (y - 20) * 0.2)) <= 1.5 || abs(x - (27.0 + (y - 20) * 0.15)) <= 1.0) -> VoxelIcons.CREAM
                        else -> null
                    }
                },
            )
        },
        "rockyhelmet" to {
            // A steel dome on a brim, ringed by big rock spikes that point outward like a burr.
            val spikes = listOf(-150.0, -120.0, -90.0, -60.0, -30.0).map { deg ->
                val a = Math.toRadians(deg); val ux = cos(a); val uy = sin(a)
                fun at(r: Double, side: Double) = 15.5 + ux * r - uy * side to 19.5 + uy * r + ux * side
                listOf(at(15.5, 0.0), at(7.0, 4.2), at(7.0, -4.2))
            }
            art(
                "rockyhelmet",
                layer { x, y -> if (spikes.any { poly(x, y, *it.toTypedArray()) }) VoxelIcons.BROWN else null },
                layer(seam = true) { x, y ->
                    when {
                        !ell(x, y, 15.5, 19.5, 9.0, 9.0) || y > 25 -> null
                        hypot(x - 12.0, y - 15.0) <= 1.6 -> GLINT
                        else -> VoxelIcons.STEEL
                    }
                },
                layer(seam = true) { x, y -> if (y in 25..27 && x in 4..27) VoxelIcons.STEEL.l else null },
            )
        },
        "weaknesspolicy" to {
            art(
                "weaknesspolicy",
                layer { x, y ->
                    when {
                        x !in 6..25 || y !in 3..28 -> null
                        x - y > 16 -> null
                        x - y >= 13 && x >= 19 && y <= 9 -> VoxelIcons.CREAM.l
                        (y in 8..9 && x in 9..17) || ((y in 13..14 || y in 18..19) && x in 9..22) -> VoxelIcons.CREAM.l
                        else -> VoxelIcons.CREAM
                    }
                },
                layer(seam = true) { x, y -> if (hypot(x - 20.5, y - 23.5) <= 4.2) VoxelIcons.RED else null },
            )
        },
        "airballoon" to {
            art(
                "airballoon",
                layer { x, y ->
                    when {
                        y in 25..29 && x in (14 + if ((y - 25) % 4 < 2) 0 else 1).let { it..it + 1 } -> VoxelIcons.CREAM.l
                        y in 22..24 && abs(x - 15.5) <= (y - 21) * 1.0 -> VoxelIcons.RED.l
                        hypot(x - 11.0, y - 8.0) <= 1.6 && hypot(x - 15.5, y - 12.5) <= 10.5 -> GLINT
                        else -> ball(x, y, 15.5, 12.5, 10.5, VoxelIcons.RED)
                    }
                },
            )
        },
        "ejectbutton" to {
            art(
                "ejectbutton",
                layer { x, y -> if (hypot(x - 15.5, y - 15.5) <= 13.6) VoxelIcons.STEEL else null },
                layer(seam = true) { x, y ->
                    when {
                        hypot(x - 15.5, y - 15.5) > 10.0 -> null
                        y in 9..15 && abs(x - 15.5) <= (y - 9) + 0.5 -> VoxelIcons.CREAM.h
                        y in 18..20 && abs(x - 15.5) <= 6.5 -> VoxelIcons.CREAM.h
                        else -> ball(x, y, 15.5, 15.5, 10.0, VoxelIcons.RED)
                    }
                },
            )
        },
        "redcard" to {
            val a = Math.toRadians(15.0)
            fun corner(u: Double, v: Double) = (15.5 + u * cos(a) - v * sin(a)) to (15.5 + u * sin(a) + v * cos(a))
            val pts = arrayOf(corner(-8.0, -12.0), corner(8.0, -12.0), corner(8.0, 12.0), corner(-8.0, 12.0))
            art("redcard", layer { x, y -> if (poly(x, y, *pts)) VoxelIcons.RED else null })
        },
        "lightclay" to {
            // A pale clay block in three-quarter view (light top, mid front, dark side) with a big glint.
            art(
                "lightclay",
                layer { x, y ->
                    when {
                        poly(x, y, 3.0 to 13.5, 19.5 to 13.5, 19.5 to 28.5, 3.0 to 28.5) -> CLAY.m
                        poly(x, y, 3.0 to 13.5, 9.5 to 7.5, 25.5 to 7.5, 19.5 to 13.5) -> CLAY.h
                        poly(x, y, 19.5 to 13.5, 25.5 to 7.5, 25.5 to 22.5, 19.5 to 28.5) -> CLAY.l
                        else -> null
                    }
                },
                layer(seam = true) { x, y -> if (sqrt(abs(x - 24.5)) + sqrt(abs(y - 7.5)) <= 2.6) VoxelIcons.GOLD.h else null },
            )
        },
        "expertbelt" to {
            art(
                "expertbelt",
                layer { x, y -> if (ell(x, y, 15.5, 14.0, 13.5, 10.0) && !ell(x, y, 15.5, 12.0, 9.5, 5.5)) DARK else null },
                layer(seam = true) { x, y ->
                    val frame = x in 10..21 && y in 17..28
                    val hole = x in 12..19 && y in 19..26
                    when {
                        !frame -> null
                        hole && x in 15..16 -> VoxelIcons.GOLD.l
                        hole -> DARK.m
                        else -> VoxelIcons.GOLD
                    }
                },
            )
        },
        "quickclaw" to {
            // One hooked talon: thick at a blue cuff on the bottom left, arching up and over, its point hooking down on the right.
            art(
                "quickclaw",
                layer { x, y ->
                    val deg = Math.toDegrees(atan2(y - 17.0, x - 16.5)).let { if (it < 90) it + 360 else it }
                    val t = (deg - 180.0) / 205.0
                    if (t in 0.0..1.0 && abs(hypot(x - 16.5, y - 17.0) - 9.5) <= (8.6 * (1 - t).pow(1.1) + 1.4) / 2) VoxelIcons.CREAM else null
                },
                layer(seam = true) { x, y -> if (y in 18..27 && x in 2..13 && ell(x, y, 7.5, 22.5, 6.0, 5.5)) VoxelIcons.BLUE else null },
            )
        },
        "scopelens" to {
            art(
                "scopelens",
                layer { x, y -> if (hypot(x - 15.5, y - 15.5) <= 13.6) VoxelIcons.GOLD else null },
                layer(seam = true) { x, y ->
                    val d = hypot(x - 15.5, y - 15.5)
                    when {
                        d > 10.0 -> null
                        (x in 15..16 || y in 15..16) && d <= 8.0 -> VoxelIcons.RED.m
                        hypot(x - 11.0, y - 11.0) <= 1.6 -> GLINT
                        else -> GLASS
                    }
                },
            )
        },
        "widelens" to {
            art(
                "widelens",
                layer { x, y -> if (ell(x, y, 15.5, 15.5, 13.6, 9.6)) VoxelIcons.STEEL else null },
                layer(seam = true) { x, y ->
                    when {
                        !ell(x, y, 15.5, 15.5, 10.6, 6.6) -> null
                        ell(x, y, 10.0, 12.5, 2.5, 1.3) -> GLINT
                        else -> GLASS
                    }
                },
            )
        },
        "zoomlens" to {
            art(
                "zoomlens",
                layer { x, y -> if (near(x, y, 19.0, 19.0, 27.0, 27.0, 5.0) || hypot(x - 12.5, y - 12.5) <= 10.6) DARK else null },
                layer(seam = true) { x, y ->
                    when {
                        hypot(x - 12.5, y - 12.5) > 7.6 -> null
                        (abs(x - 12.5) <= 1.0 && abs(y - 12.5) <= 4.5) || (abs(y - 12.5) <= 1.0 && abs(x - 12.5) <= 4.5) -> VoxelIcons.BLUE.l
                        else -> GLASS
                    }
                },
            )
        },
        "brightpowder" to {
            fun sparkle(x: Int, y: Int, cx: Double, cy: Double) = sqrt(abs(x - cx)) + sqrt(abs(y - cy)) <= 2.3
            art(
                "brightpowder",
                layer { x, y ->
                    when {
                        y in 14..28 && ell(x, y, 15.5, 28.5, 13.6, 13.0) -> if ((x * 7 + y * 5) % 11 == 0) VoxelIcons.GOLD.h else POWDER
                        sparkle(x, y, 8.0, 8.0) || sparkle(x, y, 22.5, 7.5) -> VoxelIcons.GOLD
                        else -> null
                    }
                },
            )
        },
        "kingsrock" to {
            art("kingsrock", layer { x, y ->
                val band = y in 18..27 && x in 4..27
                val points = listOf(7.5 to 7.0, 15.5 to 3.0, 23.5 to 7.0).any { (cx, tip) -> y in tip.toInt()..18 && abs(x - cx) <= (y - tip) * 0.4 + 0.5 }
                when {
                    band && y in 21..23 && listOf(9.5, 15.5, 21.5).any { abs(x - it) <= 1.0 } -> VoxelIcons.RED.m
                    band || points -> VoxelIcons.GOLD
                    else -> null
                }
            })
        },
        "ironball" to {
            art("ironball", layer { x, y -> if (hypot(x - 10.0, y - 10.0) <= 1.6) GLINT.takeIf { hypot(x - 15.5, y - 15.5) <= 13.6 } else ball(x, y, 15.5, 15.5, 13.6, IRON) })
        },
        "muscleband" to {
            art("muscleband", layer { x, y ->
                when {
                    !ell(x, y, 15.5, 15.5, 13.5, 11.0) || ell(x, y, 15.5, 11.5, 10.0, 5.0) -> null
                    y in 19..20 && !ell(x, y, 15.5, 11.5, 11.5, 6.5) -> VoxelIcons.ORANGE.l
                    else -> VoxelIcons.GOLD
                }
            })
        },
        "shellbell" to {
            art(
                "shellbell",
                layer { x, y ->
                    val half = 4.5 + (y - 6) * 0.25 + if (y > 19) (y - 19) * 0.6 else 0.0
                    val body = y in 6..25 && abs(x - 15.5) <= half
                    val knob = hypot(x - 15.5, y - 4.0) <= 2.5
                    val fan = (x - 15.5) / (y - 1.0) * 6.0
                    val ridge = body && y in 9..23 && abs(fan - round(fan)) < 0.12
                    when {
                        ridge -> SHELL.l
                        body || knob -> SHELL
                        else -> null
                    }
                },
                layer(seam = true) { x, y -> if (hypot(x - 15.5, y - 27.0) <= 2.6) VoxelIcons.GOLD else null },
            )
        },
        "bigroot" to {
            art(
                "bigroot",
                layer { x, y ->
                    val t = (y - 9) / 20.0
                    val main = t in 0.0..1.0 && abs(x - (15.5 + sin(y * 0.35) * 1.2)) <= 6.0 * (1 - t).pow(0.8) + 0.6
                    val side = near(x, y, 12.0, 15.0, 4.0, 22.0, 2.4) || near(x, y, 19.0, 18.0, 27.0, 24.0, 2.4)
                    if (main || side) ROOT else null
                },
                layer(seam = true) { x, y ->
                    if (ell(x, y, 11.0, 5.5 + (x - 11.0) * 0.3, 4.5, 2.2) || ell(x, y, 20.0, 5.5 - (x - 20.0) * 0.3, 4.5, 2.2)) LEAF else null
                },
            )
        },
        "bindingband" to {
            art("bindingband", layer { x, y ->
                val d = hypot(x - 15.5, y - 15.5)
                when {
                    d > 13.6 || d < 8.0 -> null
                    (x + y) % 8 < 2 -> VoxelIcons.CREAM.m
                    else -> VoxelIcons.PURPLE
                }
            })
        },
        "metronome" to {
            art(
                "metronome",
                layer { x, y ->
                    when {
                        !poly(x, y, 5.5 to 29.5, 26.5 to 29.5, 19.5 to 2.5, 12.5 to 2.5) -> null
                        y >= 26 -> VoxelIcons.BROWN.l
                        poly(x, y, 9.5 to 25.5, 22.5 to 25.5, 18.0 to 6.5, 14.0 to 6.5) -> VoxelIcons.CREAM.m
                        else -> VoxelIcons.BROWN
                    }
                },
                layer(seam = true) { x, y ->
                    when {
                        x in 18..21 && y in 11..14 -> VoxelIcons.GOLD
                        near(x, y, 15.5, 24.0, 22.0, 6.0, 2.0) -> DARK.m
                        else -> null
                    }
                },
            )
        },
        "lightball" to {
            val r = typeRamp("electric")
            art("lightball", layer { x, y ->
                when {
                    hypot(x - 15.5, y - 15.5) > 12.6 -> null
                    hypot(x - 10.5, y - 10.5) <= 1.5 -> GLINT
                    hypot(x - 14.5, y - 14.5) <= 7.0 -> lerp(r.h, Color.White, 0.55f)
                    else -> ball(x, y, 15.5, 15.5, 12.6, r)
                }
            })
        },
        "leek" to {
            art(
                "leek",
                layer { x, y -> if (near(x, y, 5.0, 26.0, 19.0, 12.0, 7.0)) VoxelIcons.CREAM else null },
                layer(seam = true) { x, y ->
                    if (near(x, y, 18.0, 13.0, 25.0, 4.5, 4.5) || near(x, y, 19.0, 13.0, 27.0, 10.5, 4.5)) LEAF else null
                },
            )
        },
        "terrainextender" to {
            // A small cut stone with a band in the four terrain colours (the seeds' colours) across its middle.
            val bands = listOf(typeRamp("electric"), typeRamp("grass"), MIST, typeRamp("psychic"))
            art(
                "terrainextender",
                layer { x, y ->
                    when {
                        !poly(x, y, 8.0 to 4.0, 23.0 to 4.0, 28.0 to 9.0, 28.0 to 23.0, 23.0 to 28.0, 8.0 to 28.0, 3.0 to 23.0, 3.0 to 9.0) -> null
                        poly(x, y, 8.0 to 4.0, 23.0 to 4.0, 26.0 to 7.0, 5.0 to 7.0) -> STONE.h
                        else -> STONE
                    }
                },
                layer(seam = true) { x, y -> if (y in 13..19 && x in 3..28) bands[((x - 3) * 4 / 26).coerceAtMost(3)] else null },
            )
        },
        "shedshell" to {
            // A shell split open and left behind: the empty lower half (shadowed inside, jagged rim) and its cap lifted off above.
            fun zig(v: Double) = abs(((v + 30) % 4) - 2) * 0.9
            art(
                "shedshell",
                layer { x, y ->
                    when {
                        !ell(x, y, 13.5, 19.0, 10.5, 9.5) || y < 13.5 + zig(x.toDouble()) -> null
                        ell(x, y, 13.5, 15.5, 8.5, 2.8) -> HUSK.l
                        abs(x - (9.0 + (y - 17) * 0.4)) < 0.6 && y in 17..20 -> HUSK.l // a crack
                        else -> HUSK
                    }
                },
                layer(seam = true) { x, y -> if (ell(x, y, 19.5, 10.5, 8.5, 7.5) && y <= 9.5 + zig(x.toDouble())) HUSK else null },
            )
        },
    )

    /** The competitive staples with their own drawing, in spec §1 order (after [STAPLES], which it reads). */
    val STAPLE_IDS: List<String> = STAPLES.keys.toList()

    /** Two lenses joined by a bridge: [lens] gives (in the frame, in the glass) for a lens centred at x. */
    private fun glasses(name: String, frame: Ramp, lens: (Int, Int, Double) -> Pair<Boolean, Boolean>) = art(
        name,
        layer { x, y -> if (lens(x, y, 8.5).first || lens(x, y, 22.5).first || (x in 13..18 && y in 12..13)) frame else null },
        layer { x, y ->
            val left = lens(x, y, 8.5).second; val right = lens(x, y, 22.5).second
            when {
                !left && !right -> null
                (x + y) % 9 == 0 || (x + y) % 9 == 1 -> GLINT
                else -> GLASS.m
            }
        },
    )
}
