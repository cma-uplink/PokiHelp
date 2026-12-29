package app.pokihelp.core.designsystem.art

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.art.TypeIcons.any
import app.pokihelp.core.designsystem.art.TypeIcons.line
import app.pokihelp.core.designsystem.art.TypeIcons.oval
import app.pokihelp.core.designsystem.art.TypeIcons.poly
import app.pokihelp.core.designsystem.art.TypeIcons.star
import app.pokihelp.core.designsystem.art.VoxelIcons.Ramp
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * HD 2.5D glyphs for battle conditions (weather, terrain, screens, Speed control, ally and field abilities), on the 32 grid in the
 * [StatusIcons] style: lit faces extruded down-right and ringed in ink, so they read on light and dark. Each has its own colour
 * and silhouette, apart from its neighbours and from the [TypeIcons] (terrains stand on a soil block, never a type symbol).
 * Never tinted. Decorative beside their word; draw them with [FieldIcon].
 */
object FieldIcons {
    private fun ramp(h: Long, m: Long, l: Long) = Ramp(Color(h), Color(m), Color(l))
    private val SUN = ramp(0xFFFFF0A8, 0xFFFFB627, 0xFFD9780F)
    private val SLATE = ramp(0xFFDCE4F2, 0xFF9AA8C6, 0xFF5F6C8E)
    private val CLOUD = ramp(0xFFFFFFFF, 0xFFE8EEF8, 0xFFA7B4CC)
    private val FLAKE = ramp(0xFFE0FAFF, 0xFF7FD6F5, 0xFF3A9CC4)
    private val DUST = ramp(0xFFFFE6B0, 0xFFE2AC5C, 0xFFA0702E)
    private val ELEC = ramp(0xFFFFF6B0, 0xFFF7DA3A, 0xFFB89A10)
    private val TURF = ramp(0xFFC4F28A, 0xFF62C440, 0xFF2F8A24)
    private val PSY = ramp(0xFFFFC6E6, 0xFFFF6CB8, 0xFFC23683)
    private val MIST = ramp(0xFFFFF0FC, 0xFFF0C2EC, 0xFFB884B6)
    private val WISP = ramp(0xFFFFFFFF, 0xFFEDE6F6, 0xFFB0A2C8)
    private val GLOW = ramp(0xFFFFFFFF, 0xFFFFE0F2, 0xFFD08AB4)
    private val WIND = ramp(0xFFCFFFEE, 0xFF5EE0B6, 0xFF22A07A)
    private val ROOM = ramp(0xFFE2D6FF, 0xFFA088F2, 0xFF5E48B0)
    private val MIRROR = ramp(0xFFFFD6A8, 0xFFFF9C4C, 0xFFC4621E)
    private val GLASS = ramp(0xFFDDF8FF, 0xFF8EDCF5, 0xFF3E9CC0)
    private val HAND = ramp(0xFFFFEAD6, 0xFFF6C49C, 0xFFC28A5E)
    private val FRIEND = ramp(0xFFD2E6FF, 0xFF80B0FF, 0xFF3F6EC8)
    private val FAIRY = ramp(0xFFFFD8EE, 0xFFFF92C8, 0xFFCA5290)
    private val DARK = ramp(0xFFC8B8EC, 0xFF7A60B0, 0xFF443070)
    private val MOON = ramp(0xFFF0E8FF, 0xFFCFC0F0, 0xFF8F7CC0)
    private val JADE = ramp(0xFFBDF2D6, 0xFF4FBF8E, 0xFF237A56)
    private val CLAY = ramp(0xFFFFC8A6, 0xFFD8753E, 0xFF96441C)
    private val CRIMSON = ramp(0xFFFFAAB4, 0xFFE23C50, 0xFF981E2E)
    private val SHINE = Color(0xFFFFF8EE)

    private val b = StatusArt.Box(PixelArt.ICON_GRID)

    /** A face-box shape (0..100 right and down, as [TypeIcons]) as a test on the 32 grid's pixel centres. */
    private fun Shape.px(): (Int, Int) -> Boolean = { x, y -> this((x - b.x0 + 0.5) / b.w * 100, (y - b.y0 + 0.5) / b.h * 100) }

    /** One shape, back to front; [marks] are painted on its face, the first that covers a pixel wins. */
    private fun part(shape: Shape, r: Ramp, vararg marks: Pair<Shape, Color>): StatusArt.Layer {
        val m = marks.map { (s, c) -> s.px() to c }
        return StatusArt.Layer(shape.px(), r, detail = { x, y -> m.firstOrNull { it.first(x, y) }?.second })
    }

    private fun icon(name: String, vararg parts: StatusArt.Layer) = StatusIcons.icon(name, *parts, prefix = "field")

    private fun rect(x0: Double, y0: Double, x1: Double, y1: Double): Shape = { x, y -> x in x0..x1 && y in y0..y1 }
    private fun ring(cx: Double, cy: Double, r0: Double, r1: Double): Shape = { x, y -> hypot(x - cx, y - cy) in r0..r1 }
    private fun minus(a: Shape, c: Shape): Shape = { x, y -> a(x, y) && !c(x, y) }

    /** A cloud with a flat base at 58. */
    private val cloud = any(oval(30.0, 38.0, 20.0, 18.0), oval(56.0, 30.0, 26.0, 26.0), oval(80.0, 44.0, 18.0, 16.0), rect(10.0, 38.0, 96.0, 58.0))

    /** A terrain tile: a soil block under a top layer of [top], with [feature] standing above it. */
    private fun terrain(name: String, top: Ramp, topShape: Shape, feature: StatusArt.Layer?) =
        icon(name, *listOfNotNull(part(rect(0.0, 82.0, 100.0, 100.0), VoxelIcons.BROWN), part(topShape, top), feature).toTypedArray())

    private val tile = rect(0.0, 62.0, 100.0, 80.0)

    // ---- Weather ----

    /** Sun: an amber disc ringed by eight pointed rays. */
    val sun: ImageVector by lazy {
        val rays = (0 until 8).map { k ->
            val a = k * PI / 4; val c = cos(a); val s = sin(a)
            TypeIcons.within(listOf(50 + 33 * c - 9 * s to 50 + 33 * s + 9 * c, 50 + 50 * c to 50 + 50 * s, 50 + 33 * c + 9 * s to 50 + 33 * s - 9 * c))
        }
        icon("sun", part(any(oval(50.0, 50.0, 25.0, 25.0), *rays.toTypedArray()), SUN))
    }

    /** Rain: a slate cloud over three slanting blue drops. */
    val rain: ImageVector by lazy {
        icon("rain", part(cloud, SLATE), part(any(line(10.0, 28.0, 70.0, 20.0, 94.0), line(10.0, 54.0, 70.0, 46.0, 94.0), line(10.0, 80.0, 70.0, 72.0, 94.0)), VoxelIcons.BLUE))
    }

    /** Sand: a tan twister of four streaks, narrowing to the ground. */
    val sand: ImageVector by lazy {
        icon("sand", part(any(line(14.0, 6.0, 12.0, 86.0, 12.0), line(14.0, 20.0, 36.0, 94.0, 36.0), line(14.0, 22.0, 60.0, 70.0, 60.0), line(14.0, 40.0, 84.0, 64.0, 84.0)), DUST))
    }

    /** Snow: a white cloud over three ice-blue crystals. */
    val snow: ImageVector by lazy {
        val flakes: Shape = { x, y -> listOf(24.0 to 82.0, 50.0 to 86.0, 76.0 to 82.0).any { (cx, cy) -> abs(x - cx) + abs(y - cy) <= 12 } }
        icon("snow", part(cloud, CLOUD), part(flakes, FLAKE))
    }

    // ---- Terrain: a tile on a soil block, each with its own top ----

    /** Electric Terrain: a yellow tile under a crackling zigzag. */
    val electricTerrain: ImageVector by lazy {
        val pts = listOf(4.0 to 50.0, 24.0 to 22.0, 42.0 to 48.0, 60.0 to 18.0, 78.0 to 46.0, 96.0 to 20.0)
        val zig = any(*pts.zipWithNext { (ax, ay), (bx, by) -> line(10.0, ax, ay, bx, by) }.toTypedArray())
        terrain("electric-terrain", ELEC, tile, part(zig, ELEC))
    }

    /** Grassy Terrain: a turf tile with a fringe of five grass spikes. */
    val grassyTerrain: ImageVector by lazy {
        val spikes = listOf(10.0, 30.0, 50.0, 70.0, 90.0).mapIndexed { i, cx -> poly(cx - 9, 64.0, cx, if (i % 2 == 0) 20.0 else 34.0, cx + 9, 64.0) }
        terrain("grassy-terrain", TURF, any(tile, *spikes.toTypedArray()), null)
    }

    /** Psychic Terrain: a pink tile under a watching eye. */
    val psychicTerrain: ImageVector by lazy {
        val eye: Shape = { x, y -> abs(x - 50) <= 44 && abs(y - 28) <= 22 * (1 - ((x - 50) / 44).let { it * it }) }
        terrain("psychic-terrain", PSY, tile, part(eye, GLOW, oval(50.0, 28.0, 11.0, 11.0) to PSY.l))
    }

    /** Misty Terrain: a pale lilac tile under two drifting wisps. */
    val mistyTerrain: ImageVector by lazy {
        terrain("misty-terrain", MIST, tile, part(any(line(12.0, 10.0, 24.0, 60.0, 24.0), line(12.0, 38.0, 46.0, 90.0, 46.0)), WISP))
    }

    // ---- Speed ----

    /** Tailwind: three mint wind streaks, the top one curling back. */
    val tailwind: ImageVector by lazy {
        val curl: Shape = { x, y -> hypot(x - 62, y - 18) in 6.0..18.0 && Math.toDegrees(atan2(y - 18, x - 62)) in -180.0..90.0 }
        icon("tailwind", part(any(line(12.0, 4.0, 30.0, 62.0, 30.0), curl, line(12.0, 18.0, 58.0, 96.0, 58.0), line(12.0, 4.0, 86.0, 70.0, 86.0)), WIND))
    }

    /** Trick Room: a lavender cube, lit top, shaded right face, its edges engraved. */
    val trickRoom: ImageVector by lazy {
        val hex = poly(50.0, 0.0, 93.0, 25.0, 93.0, 75.0, 50.0, 100.0, 7.0, 75.0, 7.0, 25.0)
        val edges = any(line(6.0, 50.0, 50.0, 50.0, 100.0), line(6.0, 50.0, 50.0, 7.0, 25.0), line(6.0, 50.0, 50.0, 93.0, 25.0))
        icon(
            "trick-room",
            part(hex, ROOM, edges to VoxelIcons.INK, poly(50.0, 0.0, 93.0, 25.0, 50.0, 50.0, 7.0, 25.0) to ROOM.h, poly(50.0, 50.0, 93.0, 25.0, 93.0, 75.0, 50.0, 100.0) to ROOM.l),
        )
    }

    // ---- Screens ----

    /** Reflect: a slanted orange mirror pane with two glints. */
    val reflect: ImageVector by lazy {
        icon("reflect", part(poly(14.0, 100.0, 40.0, 0.0, 86.0, 0.0, 60.0, 100.0), MIRROR, any(line(7.0, 32.0, 62.0, 56.0, 24.0), line(5.0, 42.0, 76.0, 62.0, 44.0)) to SHINE))
    }

    /** Light Screen: an upright cyan glass pane with a gold glow at its heart. */
    val lightScreen: ImageVector by lazy {
        icon("light-screen", part(rect(18.0, 0.0, 82.0, 100.0), GLASS, star(4, 50.0, 50.0, 30.0, 9.0) to VoxelIcons.GOLD.h))
    }

    /** Aurora Veil: three waving ribbons, green, teal and violet. */
    val auroraVeil: ImageVector by lazy {
        fun ribbon(c: Double, end: Double): Shape = { x, y -> abs(x - 5 * sin(y / 100 * 2 * PI) - c) <= 13 && y <= end }
        icon("aurora-veil", part(ribbon(18.0, 86.0), VoxelIcons.GREEN), part(ribbon(50.0, 100.0), VoxelIcons.TEAL), part(ribbon(82.0, 86.0), VoxelIcons.PURPLE))
    }

    /** Screens (Reflect and Light Screen together): the mirror pane behind the glass pane. */
    val screens: ImageVector by lazy {
        icon("screens", part(poly(0.0, 100.0, 20.0, 0.0, 58.0, 0.0, 38.0, 100.0), MIRROR), part(rect(46.0, 8.0, 98.0, 100.0), GLASS, star(4, 72.0, 54.0, 20.0, 6.0) to VoxelIcons.GOLD.h))
    }

    // ---- Allies ----

    /** Helping Hand: a raised open hand, four fingers and a thumb (drawn on the pixel grid so each finger keeps its gap). */
    val helpingHand: ImageVector by lazy {
        val tops = listOf(5, 2, 3, 7)
        val hand = { x: Int, y: Int ->
            val u = x - b.x0; val v = y - b.y0
            val finger = (0..3).any { i -> u in 6 + 4 * i..8 + 4 * i && v in tops[i]..13 }
            val palm = v in 12..23 && u in (6 + maxOf(0, v - 21))..(20 - maxOf(0, v - 21))
            finger || palm || StatusArt.segDist(u.toDouble(), v.toDouble(), 6.0, 17.0, 2.0, 10.0) <= 1.6
        }
        icon("helping-hand", StatusArt.Layer(hand, HAND))
    }

    /** Friend Guard: two allies side by side, the nearer one in front. */
    val friendGuard: ImageVector by lazy {
        icon(
            "friend-guard",
            part(any(oval(70.0, 26.0, 13.0, 13.0), oval(70.0, 90.0, 28.0, 40.0)), FRIEND),
            part(any(oval(34.0, 40.0, 15.0, 15.0), oval(34.0, 104.0, 32.0, 40.0)), FRIEND),
        )
    }

    /** Battery: a green cell with a terminal nub, three charge bars. */
    val battery: ImageVector by lazy {
        icon("battery", part(any(rect(0.0, 20.0, 86.0, 80.0), rect(86.0, 36.0, 100.0, 64.0)), VoxelIcons.GREEN, any(line(5.0, 30.0, 30.0, 30.0, 70.0), line(5.0, 58.0, 30.0, 58.0, 70.0)) to VoxelIcons.INK))
    }

    /** Power Spot: three gold beams rising from a red spot. */
    val powerSpot: ImageVector by lazy {
        icon("power-spot", part(oval(50.0, 86.0, 48.0, 14.0), VoxelIcons.RED), part(any(rect(18.0, 24.0, 32.0, 78.0), rect(43.0, 6.0, 57.0, 78.0), rect(68.0, 24.0, 82.0, 78.0)), VoxelIcons.GOLD))
    }

    /** Steely Spirit: a riveted steel plate with a rising chevron. */
    val steelySpirit: ImageVector by lazy {
        val plate = poly(16.0, 0.0, 84.0, 0.0, 100.0, 16.0, 100.0, 84.0, 84.0, 100.0, 16.0, 100.0, 0.0, 84.0, 0.0, 16.0)
        val rivets = any(oval(18.0, 18.0, 7.0, 7.0), oval(82.0, 18.0, 7.0, 7.0), oval(18.0, 82.0, 7.0, 7.0), oval(82.0, 82.0, 7.0, 7.0))
        icon("steely-spirit", part(plate, VoxelIcons.STEEL, any(line(8.0, 28.0, 66.0, 50.0, 40.0), line(8.0, 50.0, 40.0, 72.0, 66.0)) to VoxelIcons.INK, rivets to SHINE))
    }

    // ---- Abilities on the field ----

    /** Fairy Aura: a pink ring round a glow. */
    val fairyAura: ImageVector by lazy { icon("fairy-aura", part(ring(50.0, 50.0, 36.0, 50.0), FAIRY), part(star(4, 50.0, 50.0, 26.0, 8.0), GLOW)) }

    /** Dark Aura: a deep violet ring round a pale crescent. */
    val darkAura: ImageVector by lazy {
        icon("dark-aura", part(ring(50.0, 50.0, 36.0, 50.0), DARK), part(minus(oval(50.0, 50.0, 22.0, 22.0), oval(62.0, 42.0, 17.0, 17.0)), MOON))
    }

    /** Aura Break: a teal ring split in two, the halves pushed apart. */
    val auraBreak: ImageVector by lazy {
        val r = ring(50.0, 50.0, 34.0, 50.0)
        icon(
            "aura-break",
            part({ x, y -> r(x + 5, y + 5) && x + y + 10 < 91 }, VoxelIcons.TEAL),
            part({ x, y -> r(x - 5, y - 5) && x + y - 10 > 109 }, VoxelIcons.TEAL),
        )
    }

    /** Tablets of Ruin: an arched jade tablet with engraved lines. */
    val tabletsOfRuin: ImageVector by lazy {
        val lines = any(line(5.0, 32.0, 46.0, 68.0, 46.0), line(5.0, 32.0, 62.0, 68.0, 62.0), line(5.0, 32.0, 78.0, 58.0, 78.0))
        icon("tablets-of-ruin", part(any(rect(16.0, 30.0, 84.0, 100.0), oval(50.0, 32.0, 34.0, 30.0)), JADE, lines to VoxelIcons.INK))
    }

    /** Sword of Ruin: a steel sword pointing up and right, gold guard, brown grip. */
    val swordOfRuin: ImageVector by lazy {
        icon(
            "sword-of-ruin",
            part(any(line(10.0, 8.0, 92.0, 26.0, 74.0), oval(6.0, 94.0, 8.0, 8.0)), VoxelIcons.BROWN),
            part(any(line(14.0, 30.0, 70.0, 84.0, 16.0), poly(78.0, 10.0, 100.0, 0.0, 90.0, 22.0)), VoxelIcons.STEEL),
            part(line(12.0, 14.0, 56.0, 44.0, 86.0), VoxelIcons.GOLD),
        )
    }

    /** Vessel of Ruin: a clay urn with a gold band. */
    val vesselOfRuin: ImageVector by lazy {
        icon("vessel-of-ruin", part(any(rect(22.0, 2.0, 78.0, 16.0), rect(34.0, 14.0, 66.0, 34.0), oval(50.0, 64.0, 42.0, 34.0), rect(30.0, 90.0, 70.0, 100.0)), CLAY, rect(0.0, 50.0, 100.0, 60.0) to VoxelIcons.GOLD.m))
    }

    /** Beads of Ruin: a ring of eight crimson beads. */
    val beadsOfRuin: ImageVector by lazy {
        icon("beads-of-ruin", part(any(*(0 until 8).map { k -> oval(50 + 37 * cos(k * PI / 4), 50 + 37 * sin(k * PI / 4), 11.0, 11.0) }.toTypedArray()), CRIMSON))
    }

    /** Critical hit: a red crosshair. */
    val crit: ImageVector by lazy {
        val ticks = any(line(10.0, 50.0, 0.0, 50.0, 16.0), line(10.0, 50.0, 84.0, 50.0, 100.0), line(10.0, 0.0, 50.0, 16.0, 50.0), line(10.0, 84.0, 50.0, 100.0, 50.0))
        icon("crit", part(any(ring(50.0, 50.0, 26.0, 38.0), ticks, oval(50.0, 50.0, 10.0, 10.0)), VoxelIcons.RED))
    }

    /** [w]'s glyph; null for no weather. */
    fun of(w: Weather): ImageVector? = when (w) {
        Weather.NONE -> null
        Weather.SUN -> sun
        Weather.RAIN -> rain
        Weather.SAND -> sand
        Weather.SNOW -> snow
    }

    /** [t]'s glyph; null for no terrain. */
    fun of(t: Terrain): ImageVector? = when (t) {
        Terrain.NONE -> null
        Terrain.ELECTRIC -> electricTerrain
        Terrain.GRASSY -> grassyTerrain
        Terrain.PSYCHIC -> psychicTerrain
        Terrain.MISTY -> mistyTerrain
    }

    /** The glyph of a field ability by Showdown id ("battery", "swordofruin"), or null. */
    fun ability(id: String): ImageVector? = when (id) {
        "battery" -> battery
        "powerspot" -> powerSpot
        "steelyspirit" -> steelySpirit
        "friendguard" -> friendGuard
        "fairyaura" -> fairyAura
        "darkaura" -> darkAura
        "aurabreak" -> auraBreak
        "tabletsofruin" -> tabletsOfRuin
        "swordofruin" -> swordOfRuin
        "vesselofruin" -> vesselOfRuin
        "beadsofruin" -> beadsOfRuin
        else -> null
    }

    /** Every glyph by name, for previews and tests. */
    val all: Map<String, ImageVector> by lazy {
        mapOf(
            "sun" to sun, "rain" to rain, "sand" to sand, "snow" to snow,
            "electricTerrain" to electricTerrain, "grassyTerrain" to grassyTerrain, "psychicTerrain" to psychicTerrain, "mistyTerrain" to mistyTerrain,
            "tailwind" to tailwind, "trickRoom" to trickRoom, "reflect" to reflect, "lightScreen" to lightScreen, "auroraVeil" to auroraVeil, "screens" to screens,
            "helpingHand" to helpingHand, "friendGuard" to friendGuard, "battery" to battery, "powerSpot" to powerSpot, "steelySpirit" to steelySpirit,
            "fairyAura" to fairyAura, "darkAura" to darkAura, "auraBreak" to auraBreak,
            "tabletsOfRuin" to tabletsOfRuin, "swordOfRuin" to swordOfRuin, "vesselOfRuin" to vesselOfRuin, "beadsOfRuin" to beadsOfRuin, "crit" to crit,
        )
    }
}

/**
 * The side in dp of a 32-grid glyph that stays in a [box] dp square: the biggest whole-number scale that fits (half a dp over is not
 * seen), else, when that would leave a fifth of the box empty, the box itself.
 */
internal fun sideInBox(box: Float, density: Float): Float {
    val whole = kotlin.math.floor((box + 0.5f) * density / PixelArt.ICON_GRID).toInt() * PixelArt.ICON_GRID / density
    return if (whole >= box * 0.8f) whole else box
}

/**
 * A 32-grid HD glyph ([FieldIcons], [ItemIcons]) at the nearest whole-number scale for [size], as [StatusIcon] draws status
 * glyphs: untinted, never filtered. Decorative unless [contentDescription] is set; keep the condition's word beside it. [snug]: exactly
 * [size], so it never stands over the number or the word beside it. [inBox]: never bigger than [size], but still at a whole-number
 * scale where one fits ([sideInBox]).
 */
@Composable
fun FieldIcon(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = AppIconSize.tile, contentDescription: String? = null, snug: Boolean = false, inBox: Boolean = false) {
    val density = LocalDensity.current
    val side = when {
        snug -> size
        inBox -> sideInBox(size.value, density.density).dp
        else -> with(density) { (PixelArt.nearestScale(PixelArt.ICON_GRID, size.value, density.density) * PixelArt.ICON_GRID).toDp() }
    }
    Box(
        modifier.size(size).then(
            if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription; role = Role.Image } else Modifier,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Image(rememberVectorPainter(icon), null, Modifier.requiredSize(side))
    }
}
