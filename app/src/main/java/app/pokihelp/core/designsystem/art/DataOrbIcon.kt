package app.pokihelp.core.designsystem.art

/**
 * The app icon, the "Data orb" of design 0.51: a flat gold ball in four golds with an ink edge, a green seam at the upper left and at the
 * lower right corner, and the digits 1, 0, 4 running down between them. No line runs round the middle and nothing on it is a disc or
 * a button: it must never read as a Poke Ball. [FG] and [MONO] are [SIZE] cells square and stand in the middle of the adaptive icon, 48dp of
 * the 72dp a launcher shows, on the plain [BACKGROUND]. The launcher layers and the splash are generated from these grids (IconXmlTest); the share
 * cards draw [pixels].
 */
internal object DataOrbIcon {
    /** Cells across the ball's layer, with one clear cell all round: 48dp of the 108dp canvas, 1dp a cell. */
    const val SIZE = 48

    /** The dark theme's card colour, in light and dark. */
    const val BACKGROUND = 0xFF1A1D40.toInt()

    /** o ink (the edge and the digits), i light gold, g gold, m and d the shaded golds, s and l the seams' green and its light edge. */
    val PALETTE: Map<Char, Int> = mapOf(
        'o' to 0xFF2A1F35.toInt(), 'i' to 0xFFFFE38A.toInt(), 'g' to 0xFFFFC83D.toInt(), 'm' to 0xFFE8AC28.toInt(), 'd' to 0xFFC99418.toInt(),
        's' to 0xFF1C6E31.toInt(), 'l' to 0xFF62E080.toInt(),
    )

    /** The keys of the ball's gold. */
    const val GOLD = "igmd"

    /** The keys of the two seams. */
    const val SEAMS = "sl"

    /** The ball, its two seams and the digits. */
    val FG: List<String> = listOf(
        "................................................",
        "......................oooo......................",
        ".................oooooooooooooo.................",
        "..............oooooiiiiiiigggooooo..............",
        ".............ooossiiiiiiigggggggooo.............",
        "...........ooosssiiiiiiiggggggggggooo...........",
        "..........ooilsssiiiiiggggggggggggggoo..........",
        ".........ooilsssiiiiiggggggggggggggggoo.........",
        "........ooiilsssiiiiggggggggggggggggggoo........",
        ".......ooiilsssiiigggggggggggggggggggggoo.......",
        "......ooiilsssiiigggggggggggggggggggggggoo......",
        ".....ooiilssssiigggggggggggggggggggggggggoo.....",
        ".....oiilssssiggggooggggggggggggggggggggggo.....",
        "....ooilssssiggggoooggggggggggggggggggggggoo....",
        "...oollssssgggggggoogggggggggggggggggggggggoo...",
        "...oosssssggggggggoogggggggggggggggggggggggoo...",
        "...ossssigggggggggooggggggggggggggggggggggggo...",
        "..oosssgggggggggggooggggggggggggggggggggggggoo..",
        "..oosigggggggggggooooggggggggggggggggggggggmoo..",
        "..oiigggggggggggggggggggggggggggggggggggggmmmo..",
        "..oggggggggggggggggggggoooggggggggggggggmmmmmo..",
        "..ogggggggggggggggggggoogooggggggggggggmmmmmmo..",
        ".oogggggggggggggggggggoogoogggggggggggmmmmmmmoo.",
        ".oogggggggggggggggggggoogoogggggggggmmmmmmmmmoo.",
        ".oogggggggggggggggggggoogooggggggggmmmmmmmmmmoo.",
        ".oogggggggggggggggggggoogooggggggmmmmmmmmmmmmoo.",
        "..oggggggggggggggggggggoooggggggmmmmmmmmmmmmmo..",
        "..oggggggggggggggggggggggggggggmmmmmmmmmmmmmdo..",
        "..oggggggggggggggggggggggggggmoommmmmmmmmmmllo..",
        "..ooggggggggggggggggggggggggmooommmmmmmmmllsoo..",
        "..oogggggggggggggggggggggggmomoommmmmmmllsssoo..",
        "...ogggggggggggggggggggggmmommoommmmmmllsssso...",
        "...oogggggggggggggggggggmmmooooommmmmlsssssoo...",
        "...ooggggggggggggggggggmmmmmmmoommmmlssssddoo...",
        "....oogggggggggggggggmmmmmmmmmoommdlssssddoo....",
        ".....oggggggggggggggmmmmmmmmmmmmmdlssssdddo.....",
        ".....oogggggggggggmmmmmmmmmmmmmmdlssssdddoo.....",
        "......oogggggggggmmmmmmmmmmmmmddllsssdddoo......",
        ".......oogggggggmmmmmmmmmmmmmdddlsssdddoo.......",
        "........ooggggmmmmmmmmmmmmmmdddlsssdddoo........",
        ".........ooggmmmmmmmmmmmmmdddddlsssddoo.........",
        "..........oommmmmmmmmmmmmdddddlsssddoo..........",
        "...........ooommmmmmmmmdddddddlsssooo...........",
        ".............ooommmmmmdddddddlssooo.............",
        "..............ooooommddddddddooooo..............",
        ".................oooooooooooooo.................",
        "......................oooo......................",
        "................................................",
    )

    /** The themed icon: one shape, the ball with the seams and the digits cut out. */
    val MONO: List<String> = listOf(
        "................................................",
        "......................MMMM......................",
        ".................MMMMMMMMMMMMMM.................",
        "..............MMMMMMMMMMMMMMMMMMMM..............",
        ".............MMM..MMMMMMMMMMMMMMMMM.............",
        "...........MMM...MMMMMMMMMMMMMMMMMMMM...........",
        "..........MMMM...MMMMMMMMMMMMMMMMMMMMM..........",
        ".........MMMM...MMMMMMMMMMMMMMMMMMMMMMM.........",
        "........MMMMM...MMMMMMMMMMMMMMMMMMMMMMMM........",
        ".......MMMMM...MMMMMMMMMMMMMMMMMMMMMMMMMM.......",
        "......MMMMM...MMMMMMMMMMMMMMMMMMMMMMMMMMMM......",
        ".....MMMMM....MMMMMMMMMMMMMMMMMMMMMMMMMMMMM.....",
        ".....MMMM....MMMMM..MMMMMMMMMMMMMMMMMMMMMMM.....",
        "....MMMM....MMMMM...MMMMMMMMMMMMMMMMMMMMMMMM....",
        "...MMMM....MMMMMMM..MMMMMMMMMMMMMMMMMMMMMMMMM...",
        "...MM.....MMMMMMMM..MMMMMMMMMMMMMMMMMMMMMMMMM...",
        "...M....MMMMMMMMMM..MMMMMMMMMMMMMMMMMMMMMMMMM...",
        "..MM...MMMMMMMMMMM..MMMMMMMMMMMMMMMMMMMMMMMMMM..",
        "..MM.MMMMMMMMMMMM....MMMMMMMMMMMMMMMMMMMMMMMMM..",
        "..MMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMM..",
        "..MMMMMMMMMMMMMMMMMMMMM...MMMMMMMMMMMMMMMMMMMM..",
        "..MMMMMMMMMMMMMMMMMMMM..M..MMMMMMMMMMMMMMMMMMM..",
        ".MMMMMMMMMMMMMMMMMMMMM..M..MMMMMMMMMMMMMMMMMMMM.",
        ".MMMMMMMMMMMMMMMMMMMMM..M..MMMMMMMMMMMMMMMMMMMM.",
        ".MMMMMMMMMMMMMMMMMMMMM..M..MMMMMMMMMMMMMMMMMMMM.",
        ".MMMMMMMMMMMMMMMMMMMMM..M..MMMMMMMMMMMMMMMMMMMM.",
        "..MMMMMMMMMMMMMMMMMMMMM...MMMMMMMMMMMMMMMMMMMM..",
        "..MMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMM..",
        "..MMMMMMMMMMMMMMMMMMMMMMMMMMMM..MMMMMMMMMMMMMM..",
        "..MMMMMMMMMMMMMMMMMMMMMMMMMMM...MMMMMMMMMMM.MM..",
        "..MMMMMMMMMMMMMMMMMMMMMMMMMM.M..MMMMMMMMM...MM..",
        "...MMMMMMMMMMMMMMMMMMMMMMMM.MM..MMMMMMMM....M...",
        "...MMMMMMMMMMMMMMMMMMMMMMMM.....MMMMMM.....MM...",
        "...MMMMMMMMMMMMMMMMMMMMMMMMMMM..MMMMM....MMMM...",
        "....MMMMMMMMMMMMMMMMMMMMMMMMMM..MMMM....MMMM....",
        ".....MMMMMMMMMMMMMMMMMMMMMMMMMMMMMM....MMMM.....",
        ".....MMMMMMMMMMMMMMMMMMMMMMMMMMMMM....MMMMM.....",
        "......MMMMMMMMMMMMMMMMMMMMMMMMMMMM...MMMMM......",
        ".......MMMMMMMMMMMMMMMMMMMMMMMMMM...MMMMM.......",
        "........MMMMMMMMMMMMMMMMMMMMMMMM...MMMMM........",
        ".........MMMMMMMMMMMMMMMMMMMMMMM...MMMM.........",
        "..........MMMMMMMMMMMMMMMMMMMMM...MMMM..........",
        "...........MMMMMMMMMMMMMMMMMMMM...MMM...........",
        ".............MMMMMMMMMMMMMMMMM..MMM.............",
        "..............MMMMMMMMMMMMMMMMMMMM..............",
        ".................MMMMMMMMMMMMMM.................",
        "......................MMMM......................",
        "................................................",
    )

    /** The ball alone, for the foot of a shared picture; 0 is clear. */
    val ball: IntArray by lazy { IntArray(SIZE * SIZE) { i -> PALETTE[FG[i / SIZE][i % SIZE]] ?: 0 } }

    /** The icon as a launcher shows it, ball and background, row by row. */
    val pixels: IntArray by lazy { IntArray(SIZE * SIZE) { i -> PALETTE[FG[i / SIZE][i % SIZE]] ?: BACKGROUND } }
}
