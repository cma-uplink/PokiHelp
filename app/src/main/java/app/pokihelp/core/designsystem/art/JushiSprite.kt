package app.pokihelp.core.designsystem.art

/**
 * Jushi (十四 "fourteen" / 重士 "heavy warrior"), the mascot: a chibi guardian in a white hood and white plate with gold trim, a
 * gold "14" on the chest, a green collar and tabard, and his shield on his back. 32 x 32 pixel art, one character per pixel,
 * '.' clear; colours from [palette]. Every pose is [IDLE] plus a few edits and the stamps below ([JushiFrames]). The app draws
 * it at whole scales only: 3x in the corner spot, 6x in empty states.
 */
internal object JushiSprite {
    const val SIZE = 32

    /** The outline: ink on light pages; charcoal on dark pages, the owner's pick. */
    const val INK = 0xFF141519.toInt()
    const val INK_DARK = 0xFF3A3C48.toInt()

    val palette: Map<Char, Int> = mapOf(
        'a' to 0xFF4B7648.toInt(), // green
        'd' to 0xFF7C4E30.toInt(), // brown
        'e' to 0xFFF5CB87.toInt(), // gold, light
        'f' to 0xFF4F4C4C.toInt(), // grey, dark
        'g' to 0xFF30543A.toInt(), // green, shade
        'i' to 0xFFE1AB4A.toInt(), // gold
        'j' to 0xFFEFEFE4.toInt(), // white plate, light
        'k' to 0xFFB7B7B6.toInt(), // grey
        'm' to 0xFFAB7133.toInt(), // brown, light
        'n' to 0xFF8F9095.toInt(), // grey, mid
        'o' to 0xFF141519.toInt(), // outline (ink on light pages, charcoal on dark ones)
        'p' to 0xFFD39649.toInt(), // gold, warm
        'q' to 0xFF433430.toInt(), // brown, dark
        's' to 0xFFD5D6CC.toInt(), // white plate
        't' to 0xFFF7C59D.toInt(), // skin
        'u' to 0xFFD98F6B.toInt(), // skin, shade
        'x' to 0xFF18191E.toInt(), // inner dark (stays dark on both pages)
        'r' to 0xFFD9504A.toInt(), // red: a problem
        'w' to 0xFFFFFFFF.toInt(), // white: sparkles and glints
        'b' to 0xFF5D8FC9.toInt(), // blue: sleep and sweat
        'y' to 0xFFFFE680.toInt(), // bright gold: the glowing 14
    )

    /** The idle pose: the approved drawing every other pose is made from. */
    val IDLE: List<String> = listOf(
        "................................",
        "............ooooo...............",
        "...........osjssno..............",
        "..........osjssssso.............",
        ".........osaaasssnno............",
        ".........oaxxxassno.............",
        "........oaxxxxxasaxoooo.........",
        "........oaxxxxxxaaxmpieo........",
        "........oaxuttuuxaaxnndeeo......",
        "........osxttttuxnnxnssdpeo.....",
        "........oxnxttuxnxemxsssdio.....",
        ".......ojpxaxxxgxepskxssdio.....",
        "......ojspxgaaagxisjsxssdio.....",
        "......osnpnsnnnsxissimxsdio.....",
        "......opmxjijijijxppdxaaio......",
        ".......oqxjijiiisdxqfxaaio......",
        ".......ofxsisssisnxxxkxdio......",
        "......oixxmnssmxnqxeikxio.......",
        ".....ojnmxxnnnxmxxijnxdio.......",
        ".....oimxxqdipdxdjqmxndmo.......",
        ".....osqxqsxxxxxqsnxnnpo........",
        ".....odqxspdggdpxqpxndpo........",
        "......ooopxiaaixixqdxpo.........",
        ".........oqiaaiqxqxqdo..........",
        "........ojfiaaiqjsqxqdo.........",
        "........osnxiixxssmxoqdo........",
        ".........omnxodmxmno.oddo.......",
        ".........osno.ooxjso..ojo.......",
        "........oimno...osmo...oo.......",
        ".......ojsnxo...ofjso...........",
        ".......ooooo.....oooo...........",
        "................................",
    )
}
