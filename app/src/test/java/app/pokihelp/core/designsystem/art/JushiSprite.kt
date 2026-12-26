package app.pokihelp.core.designsystem.art

/**
 * Jushi (十四 "fourteen" / 重士 "heavy warrior"), v4 idle pose: chunky 32 x 32 pixel art placed by hand, one character per pixel,
 * '.' clear, colours from [palette]. A chibi guardian about 2.2 heads tall in a 3/4 view facing the viewer's left: a green hood
 * with its point falling back and a gold hem round the face, white plate with gold trim and a gold "14" on the chest, a brown
 * belt and shield strap, a green tabard, white greaves with gold knee cops, and the white, gold-rimmed shield on his back over
 * the near shoulder. No weapon. Drawn at whole scales: 3x for the small slot, 6x for the big one. Not in the app yet.
 */
internal object JushiSprite {
    val palette: Map<Char, Int> = mapOf(
        'o' to 0xFF1A1A24.toInt(), // ink outline (turns to the light rim on dark pages)
        'G' to 0xFF1E3820.toInt(), // green, shade
        'g' to 0xFF2F5A30.toInt(), // green, base
        'h' to 0xFF4E8442.toInt(), // green, light
        'S' to 0xFFC8805E.toInt(), // skin, shade
        's' to 0xFFF3C49A.toInt(), // skin
        'p' to 0xFFE8807A.toInt(), // blush
        'e' to 0xFF2A1E30.toInt(), // eyes
        'w' to 0xFFFFFFFF.toInt(), // eye shine
        'Q' to 0xFF7C86A6.toInt(), // white plate, deep gap
        'q' to 0xFFBAC2D6.toInt(), // white plate, shade
        'W' to 0xFFF6F2E8.toInt(), // white plate
        'a' to 0xFFA85E1A.toInt(), // gold, shade
        'y' to 0xFFF0AE2E.toInt(), // gold
        'Y' to 0xFFFFE27A.toInt(), // gold, light
        'B' to 0xFF4A2C1A.toInt(), // brown, shade
        'b' to 0xFF80502C.toInt(), // brown
        'k' to 0x40000000.toInt(), // floor shadow
    )

    val GRID: List<String> = listOf(
        "................................",
        ".........oooooo.................",
        ".......oohhhhggoo...............",
        "......ohhhgggggGoo..............",
        ".....ohhgggggggGGoo.............",
        ".....ohggggggggGGGGoo...........",
        "....ohgyyyyyyyygGGGGGo..........",
        "....ohySSSSSSSSagGGGGGoooooo....",
        "....ogysssssssSagGGGGGGoYYyo....",
        "....ogysesswesSagGGGGGGGoWao....",
        "....ogysesseesSagGGGGGooyWao....",
        "....ogysssSspsSagGGGGoWyYyao....",
        "....oGysssssssSagGGGoWWyyyao....",
        "....oGGaaaaaaaaoooooyWWqqqao....",
        "..ooooWWWWWWWWoWWWWqoWqqqqao....",
        ".oWWWoWWyWWyWyoWWWqqqoqqqao.....",
        ".oWWqoWyyWWyWyoyyyyyaoaaao......",
        ".oyyyoWWyWWyyyWoWWqqo.ooo.......",
        "..ogGoWWyWWWWyWoyyyao...........",
        "..ogGoWyyyWWWyWWogGo............",
        "..ogGoqqqqqqqqqqogGo............",
        ".oWWobbbbyybbbbBoggo............",
        ".oWqoWWqQWgghQWqoWqo............",
        "..oooqqQoWgghoqQoqqo............",
        "....oWWo.ogghoWWooo.............",
        "....oyYo.ogGooyYo...............",
        "....oWqo.oGo.oWqo...............",
        "...oWWqo..o..oWWqo..............",
        "..obbbBo.....obbbBo.............",
        ".obbbbBo.....obbbbbBo...........",
        ".ooooooo.....oooooooo...........",
        "....kkkkkkkkkkkkkkkkkkkkkkk.....",
    )
}
