package app.pokihelp.feature.teams.share

/**
 * The owner's Lantern glow icon (docs/brand/src/icons.txt, `@icon lantern-glow`): the teal glow rings with the lantern on top, as
 * 36 x 36 ARGB pixels for the share card. A copy of the grids the launcher icon is generated from (launcher art can't be drawn
 * from resources here: icons are drawn in code); LanternGlowArtTest keeps it equal to icons.txt.
 */
internal object LanternGlowArt {
    const val SIZE = 36

    internal val PALETTE: Map<Char, Int> = mapOf('K' to 0xFF2A1F35.toInt(), 'A' to 0xFF00566F.toInt(), 'B' to 0xFF0A6C83.toInt(), 'J' to 0xFF16829A.toInt(), 'M' to 0xFF24305C.toInt(), 'G' to 0xFFFFC83D.toInt(), 'Y' to 0xFFFFE38A.toInt(), 'C' to 0xFFFFF8E6.toInt(), 'O' to 0xFFC99418.toInt(), 'N' to 0xFF3A4C88.toInt())

    internal val BG = listOf(
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAABBBBBBBBAAAAAAAAAAAAAA",
        "AAAAAAAAAAABBBBBBBBBBBBBBAAAAAAAAAAA",
        "AAAAAAAAAABBBBBBBBBBBBBBBBAAAAAAAAAA",
        "AAAAAAAABBBBBBBBBBBBBBBBBBBBAAAAAAAA",
        "AAAAAAABBBBBBBBBBBBBBBBBBBBBBAAAAAAA",
        "AAAAAABBBBBBBBJJJJJJJJBBBBBBBBAAAAAA",
        "AAAAAABBBBBBJJJJJJJJJJJJBBBBBBAAAAAA",
        "AAAAABBBBBBJJJJJJJJJJJJJJBBBBBBAAAAA",
        "AAAABBBBBBJJJJJJJJJJJJJJJJBBBBBBAAAA",
        "AAAABBBBBJJJJJJJJJJJJJJJJJJBBBBBAAAA",
        "AAAABBBBBJJJJJJJJJJJJJJJJJJBBBBBAAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAAABBBBBJJJJJJJJJJJJJJJJJJBBBBBAAAA",
        "AAAABBBBBJJJJJJJJJJJJJJJJJJBBBBBAAAA",
        "AAAABBBBBBJJJJJJJJJJJJJJJJBBBBBBAAAA",
        "AAAAABBBBBBJJJJJJJJJJJJJJBBBBBBAAAAA",
        "AAAAAABBBBBBJJJJJJJJJJJJBBBBBBAAAAAA",
        "AAAAAABBBBBBBBJJJJJJJJBBBBBBBBAAAAAA",
        "AAAAAAABBBBBBBBBBBBBBBBBBBBBBAAAAAAA",
        "AAAAAAAABBBBBBBBBBBBBBBBBBBBAAAAAAAA",
        "AAAAAAAAAABBBBBBBBBBBBBBBBAAAAAAAAAA",
        "AAAAAAAAAAABBBBBBBBBBBBBBAAAAAAAAAAA",
        "AAAAAAAAAAAAAABBBBBBBBAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
    )

    internal val FG = listOf(
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "................KKKK................",
        "...............KKKKKK...............",
        ".............KKKNNNNKKK.............",
        "............KNNNNNNNNNNK............",
        "...........KNNNNNNNNNNNNK...........",
        "..........KNMMMMMMMMMMMMMK..........",
        "...........KKKKKKKKKKKKKOK..........",
        "...........KGGKGGGGGKGGKOK..........",
        "...........KYGKGGYGGKYGKOK..........",
        "...........KYGKGYYGGKYGKOK..........",
        "...........KYGKYYYYGKGGKOK..........",
        "...........KGGKYCCYGKGGKOK..........",
        "...........KGGKYCCYGKGGKOK..........",
        "...........KGGKYCYYGKGGKOK..........",
        "...........KGGKGYYGGKGGKOK..........",
        "...........KGGKGGGGGKGGKOK..........",
        "...........KGGKGGGGGKGGKK...........",
        "..........KNNNNNNNNNNNNNNK..........",
        "..........KNNNNNNNNNNNNNNK..........",
        "...........KMMMMMMMMMMMMK...........",
        "............KKKKKKKKKKKK............",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
    )

    /** Background and lantern as one picture, row by row. */
    val pixels: IntArray by lazy {
        IntArray(SIZE * SIZE) { i ->
            val f = FG[i / SIZE][i % SIZE]
            PALETTE.getValue(if (f == '.') BG[i / SIZE][i % SIZE] else f)
        }
    }
}
