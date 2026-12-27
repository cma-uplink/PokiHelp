package app.pokihelp.core.designsystem.art

/**
 * The app icon, "Data orb icon": a smooth gold ball, lit from the top left (a white glint and a light-gold crescent) and turning to
 * deep bronze at the lower right, with a thin green rim light along its shadow edge. Two tilted green meridian arcs meet near a pole
 * at the upper left, each with small bright nodes, while chunky 1, 0 and 4 digits ride two tilted orbit rings around it and smaller
 * ones drift away. No line runs round the middle and nothing on it is a disc or a button: it must never read as a Poke Ball. Behind
 * it a near-black green with a soft glow and a faint floor reflection. Pixel art at 2dp a cell on the 108dp adaptive-icon canvas:
 * [BG] covers it edge to edge (54 cells), [FG] and [MONO] are 32 cells placed at cell [FG_AT] (22dp), inside the 66dp safe zone. The
 * launcher layers are generated from these grids (IconXmlTest); the share cards draw [pixels].
 */
internal object DataOrbIcon {
    /** Cells across the background, the whole 108dp canvas. */
    const val BG_CELLS = 54

    /** Cells across the orb layer and where it starts on the background grid. */
    const val FG_CELLS = 32
    const val FG_AT = 11

    /** The share cards' picture: the 72dp a launcher shows (cells 9..44), [SIZE] cells square. */
    const val SIZE = 36
    private const val VISIBLE_AT = 9

    /** Near-black green, lighter towards the glow behind the orb; C is the faint floor reflection. */
    val BG_PALETTE: Map<Char, Int> = mapOf(
        'A' to 0xFF0E1A13.toInt(), 'B' to 0xFF132519.toInt(), 'J' to 0xFF18301F.toInt(), 'K' to 0xFF1D3B27.toInt(), 'C' to 0xFF16301F.toInt(),
    )

    /**
     * The orb's colours: the mascot's gold ramp and ink outline ([JushiSprite.palette]: d, m, p, i, e, w, o) with D the deepest
     * bronze, and the data glow: G bright green, L green, W the arcs' bright nodes, R the rim light, Z dim green (rim light in
     * shadow, the orbit rings), Y bright gold digits.
     */
    val PALETTE: Map<Char, Int> = JushiSprite.palette + mapOf(
        'D' to 0xFF6B4A2E.toInt(), 'G' to 0xFF7DFFA6.toInt(), 'L' to 0xFF3CCB6E.toInt(), 'W' to 0xFFE2FFEC.toInt(),
        'R' to 0xFF3CCB6E.toInt(), 'Z' to 0xFF1F7A45.toInt(), 'Y' to 0xFFFFE680.toInt(),
    )

    /** The keys of the ball's metal, from the deepest bronze to the glint. */
    const val METAL = "Ddmpiew"

    /** The keys of the glowing meridian arcs and their nodes. */
    const val SEAMS = "GLW"

    /** Glow and floor reflection, full bleed. */
    val BG: List<String> = listOf(
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAABBBBBBBBBBAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAABBBBBBBBBBBBBBBBAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAABBBBBBBBBBBBBBBBBBBBAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAABBBBBBBBBBBBBBBBBBBBBBBBAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAABBBBBBBBBBBBBBBBBBBBBBBBBBAAAAAAAAAAAAAA",
        "AAAAAAAAAAAABBBBBBBBBBBJJJJJJJJBBBBBBBBBBBAAAAAAAAAAAA",
        "AAAAAAAAAAABBBBBBBBBJJJJJJJJJJJJJJBBBBBBBBBAAAAAAAAAAA",
        "AAAAAAAAAABBBBBBBBJJJJJJJJJJJJJJJJJJBBBBBBBBAAAAAAAAAA",
        "AAAAAAAAAABBBBBBBJJJJJJJJJJJJJJJJJJJJBBBBBBBAAAAAAAAAA",
        "AAAAAAAAABBBBBBJJJJJJJKKKKKKKKKKJJJJJJJBBBBBBAAAAAAAAA",
        "AAAAAAAABBBBBBJJJJJJKKKKKKKKKKKKKKJJJJJJBBBBBBAAAAAAAA",
        "AAAAAAAABBBBBBJJJJJKKKKKKKKKKKKKKKKJJJJJBBBBBBAAAAAAAA",
        "AAAAAAABBBBBBJJJJKKKKKKKKKKKKKKKKKKKKJJJJBBBBBBAAAAAAA",
        "AAAAAAABBBBBJJJJJKKKKKKKKKKKKKKKKKKKKJJJJJBBBBBAAAAAAA",
        "AAAAAABBBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBBAAAAAA",
        "AAAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAAA",
        "AAAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAAA",
        "AAAAABBBBBBJJJKKKKKKKKKKKKKKKKKKKKKKKKKKJJJBBBBBBAAAAA",
        "AAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAA",
        "AAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAA",
        "AAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAA",
        "AAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAA",
        "AAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAA",
        "AAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAA",
        "AAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAA",
        "AAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAA",
        "AAAAABBBBBBJJJKKKKKKKKKKKKKKKKKKKKKKKKKKJJJBBBBBBAAAAA",
        "AAAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAAA",
        "AAAAAABBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBAAAAAA",
        "AAAAAABBBBBBJJJJKKKKKKKKKKKKKKKKKKKKKKJJJJBBBBBBAAAAAA",
        "AAAAAAABBBBBJJJJJKKKKKKKKKKKKKKKKKKKKJJJJJBBBBBAAAAAAA",
        "AAAAAAABBBBBBJJJJKKKKKKKKKKKKKKKKKKKKJJJJBBBBBBAAAAAAA",
        "AAAAAAAABBBBBBJJJJJKKKKKKKKKKKKKKKKJJJJJBBBBBBAAAAAAAA",
        "AAAAAAAABBBBBBJJJJJJKKKKKKKKKKKKKKJJJJJJBBBBBBAAAAAAAA",
        "AAAAAAAAABBBBBBJJJJJJJKKKKKKKKKKJJJJJJJBBBBBBAAAAAAAAA",
        "AAAAAAAAAABBBBBBBJJJJJJJJJJJJJJJJJJJJBBBBBBBAAAAAAAAAA",
        "AAAAAAAAAABBBBBBBBJJJJJJJJJJJJJJJJJJBBBBBBBBAAAAAAAAAA",
        "AAAAAAAAAAABBBBBBBBBJJJJJJJJJJJJJJBBBBBBBBBAAAAAAAAAAA",
        "AAAAAAAAAAAABBBBBBBBBBBJJJJJJJJBBBBBBBBBBBAAAAAAAAAAAA",
        "AAAAAAAAAAAAAABBBBBCCCCCCCCCCCCCCCCBBBBBAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAABCCCCCCCCCCCCCCCCCCCCCCBAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAACCCCCCCCCCCCCCCCCCCCCCAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAACCCCCCCCCCCCCCCCAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAABBBBBBBBBBAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
    )

    /** The ball, its meridian arcs and rim light, the orbit rings and the digits. */
    val FG: List<String> = listOf(
        ".........................L......",
        "......ZZ................LL......",
        "......ZZ.................L......",
        ".........................L......",
        "............oooooooo........ZZ..",
        "..........ooiiiiiippoo......ZZ..",
        "..Y.Y...ooeeeeeiiipppmoo........",
        "..YZYZZoieeeeeeiiiipppmdo.......",
        "..YYY.oieeeeeeeiiiipppmmdo......",
        "..L.Y.oeeeeeeeeiiippppmmdoZZZZY.",
        "..L.YoieGGeewwiiiipppmmmdZo..YY.",
        "..LL.oiGeGGwwwwiiipppmmmdZo...Y.",
        "...LoiiGeeGGwwiiippppmmddDZo.LY.",
        "...LoiiiGiiGGiiippppmmmddDZoLYYY",
        "....oiiiGiiiGWippppmmmddDDZoL...",
        "....opiiGiiiiGGpppmmmmddDDRo....",
        "....oppiiGipppGGpmmmmddDDDRo....",
        "...ZoppppGWppppGGmmmdddDDDRo....",
        "..ZZopppppGpppmmmGmdddDDDDRoZ...",
        ".GZ.ommppppGmmmmmmLddDDDDDRoZ...",
        "GG...ommmmmmGmmmdddWLDDDDRo.ZZ..",
        ".GL..odmmmmmmGddddDDLLDDDRoGGG..",
        ".GLLLLodddddddLdDDDDDLLDRo.G.G..",
        "GGG...oZddddddDLDDDDDDDLLo.GLG..",
        ".......oZZDDDDDDWLDDDDRRoLLGLG..",
        "........ooZZDDDDDDLLLLoo...GGG..",
        "...L.L....ooRRRRRRRRoo..........",
        "...LLL......oooooooo............",
        ".....L...Z............L.........",
        "........ZZ...........LL..ZZ.....",
        ".........Z............L..ZZ.....",
        ".........Z............L.........",
    )

    /** The themed icon: the ball's silhouette with the arcs cut out, and the digits. */
    val MONO: List<String> = listOf(
        "................................",
        "................................",
        "................................",
        "................................",
        "............MMMMMMMM............",
        "..........MMMMMMMMMMMM..........",
        "..M.M...MMMMMMMMMMMMMMMM........",
        "..M.M..MMMMMMMMMMMMMMMMMM.......",
        "..MMM.MMMMMMMMMMMMMMMMMMMM......",
        "....M.MMMMMMMMMMMMMMMMMMMM....M.",
        "....MMMM..MMMMMMMMMMMMMMMMM..MM.",
        ".....MM.M..MMMMMMMMMMMMMMMM...M.",
        "....MMM.MM..MMMMMMMMMMMMMMMM..M.",
        "....MMMM.MM..MMMMMMMMMMMMMMM.MMM",
        "....MMMM.MMM..MMMMMMMMMMMMMM....",
        "....MMMM.MMMM..MMMMMMMMMMMMM....",
        "....MMMMM.MMMM..MMMMMMMMMMMM....",
        "....MMMMM..MMMM..MMMMMMMMMMM....",
        "....MMMMMM.MMMMMM.MMMMMMMMMM....",
        ".M..MMMMMMM.MMMMMM.MMMMMMMMM....",
        "MM...MMMMMMM.MMMMMM..MMMMMM.....",
        ".M...MMMMMMMM.MMMMMM..MMMMMMMM..",
        ".M....MMMMMMMM.MMMMMM..MMM.M.M..",
        "MMM...MMMMMMMMM.MMMMMMM..M.M.M..",
        ".......MMMMMMMMM..MMMMMMM..M.M..",
        "........MMMMMMMMMM....MM...MMM..",
        "..........MMMMMMMMMMMM..........",
        "............MMMMMMMM............",
        "................................",
        "................................",
        "................................",
        "................................",
    )

    /** The visible 72dp of glow and orb as one picture, row by row. */
    val pixels: IntArray by lazy {
        IntArray(SIZE * SIZE) { i ->
            val x = VISIBLE_AT + i % SIZE
            val y = VISIBLE_AT + i / SIZE
            val f = FG.getOrNull(y - FG_AT)?.getOrNull(x - FG_AT) ?: '.'
            if (f == '.') BG_PALETTE.getValue(BG[y][x]) else PALETTE.getValue(f)
        }
    }
}
