package app.pokihelp.core.designsystem.art

/**
 * Jushi (十四 "fourteen" / 重士 "heavy warrior"), idle pose, drawn pixel by pixel in a 3/4 view turned to the viewer's left: one
 * character per pixel, '.' clear, colours from [palette]. One light from the top left; ramps shift cooler (purple) into shade and
 * warmer into light; lit edges get a coloured outline, the shadow side the ink line. [GRID_32] is redrawn by hand, not scaled.
 * Not in the app yet: the owner approves the look before the other poses are drawn.
 */
internal object JushiSprite {
    val palette: Map<Char, Int> = mapOf(
        '1' to 0xFF2A2152.toInt(), // navy, deepest shade (purple-shifted)
        '2' to 0xFF363F7E.toInt(), // navy, shade
        '3' to 0xFF4A62A4.toInt(), // navy, base
        '4' to 0xFF7395CC.toInt(), // navy, light
        '5' to 0xFFD2E6F2.toInt(), // navy, specular glint
        'a' to 0xFF7A3018.toInt(), // gold, line and deepest shade
        'b' to 0xFFC2641C.toInt(), // gold, shade
        'c' to 0xFFF0AE30.toInt(), // gold, base
        'd' to 0xFFFFE38A.toInt(), // gold, light
        'e' to 0xFFFFFBEA.toInt(), // hot white: eye shine and lantern core
        'h' to 0x50160C26.toInt(), // floor shadow
        'k' to 0x28160C26.toInt(), // floor shadow, soft edge
        'n' to 0xFF2C2A5E.toInt(), // coloured outline on lit navy edges
        'o' to 0xFF160C26.toInt(), // ink: outer outline on the shadow side (turns to the light rim on dark pages)
        'r' to 0xFF4A0E34.toInt(), // crimson, line and shade
        's' to 0xFF8C1A3C.toInt(), // crimson, shade
        't' to 0xFFC9303F.toInt(), // crimson, base
        'u' to 0xFFF06A55.toInt(), // crimson, warm light
        'v' to 0xFF120A22.toInt(), // visor slit
        'w' to 0xFF3A3958.toInt(), // steel, shade
        'x' to 0xFF6B7598.toInt(), // steel, base
        'y' to 0xFFA9B8CE.toInt(), // steel, light
        'z' to 0xFFEEF3F5.toInt(), // steel, glint
    )

    val GRID_64: List<String> = listOf(
        "................................................................",
        ".............................rrrrrr.............................",
        "...........................rrtuuutttrrr.........................",
        "..........................rtuutttttsssrr........................",
        ".........................rttttssssssssssrr......................",
        ".........................rabbarrrrrsssssssr.....................",
        "......................nnnnaccaoo...rrrsssr......................",
        "...................nnn4455abba22ooo...rrsr......................",
        ".................nn4455544433322211oo...r.......................",
        "................n44555444333332221111oo.........................",
        "...............n4455444333333322211111bbo.......................",
        "..............n444544433333333222bbbbbaaao......................",
        ".............addd44443333333cccccaaaaa111o......................",
        ".............abbbddddcccccccbbbbb11111111o......................",
        ".............n222bbbbbbbbbbb2222211111111o......................",
        ".............n3332222222222222222vvvvv111o......................",
        ".............n3vv33333333333vvvvvvvvvvdc1o......................",
        ".............n3dcvvvvvvvvvvvvvvvvvvvvvba1o......................",
        ".............n3cbvvvvvvedcvvvvvvv22222111o......................",
        ".............n3vvvvvvvvdccvvvvvvv11111111o......................",
        ".............n344vvvvvvcbbvv2222211111111o......................",
        ".............n333444444444442222211111111o......................",
        ".............n333333333333332222211111111o......................",
        ".............n333313313313312121211111bbbo......................",
        ".............n3333133133133121212bbbbbaaao......................",
        ".............acdd33333333332cccccaaaaaooo.......................",
        ".............abbbcdddcccccccbbbbbooooorro.......................",
        "..............aaabbbbbbbbbbboooootssssrro.......................",
        "................aaaaaaaaaaootttttssssssrro......................",
        ".............rrrrssssssssssssssssssnnnnnnooo....................",
        "............rtuutrttttttttttttttsnn445544433oo..................",
        "............rtutsrttttttttttttttn4455444433322o.................",
        "..........nnrttssrsssssssssssssn444444333333221o................",
        "........nn4rtsrrn22222222222222n453333333333221o................",
        ".......n44543333n34444444333333n331333333322211o................",
        ".......n44333332n34554445333333adddcaaaaaaaaaaaaaaaaaooo........",
        "......rn33333322n344443344333332aaaadddccccccccccccccbao........",
        "......radccccbbbn333333343333322n44adcbbbbbbbbbbbbbbabao........",
        "......raabbbbaaan333333343333322n33adc2222222222222babao........",
        "......rtn4333222n233333343333222accadc24444cdb33333babao........",
        ".....rtsn3332211n2233333333322222aaadc24433b2a33333babao........",
        ".....rutadccbbaan22233333322222n32oadc2433adcca3332babao........",
        ".....rtsrn3321o.n12222222222222n32oadc233adcccba332babao........",
        "....rtsr.n3321oad11111111111cccn21oadc233bcdddca322babao........",
        "....rsr..n3211oacdddddwzywcccccn21oadc234bcdedca322babao........",
        "....rr..nyzyxwoabcccccwyxwccbbbbnzyyxo234bdeeeda422babao........",
        "........nzyyxxwn4bbbbbwwwwbb3333nyzyxwo34bdeeeda422babao........",
        "........nyyxxwwn44444rutttsr3333nyxwxwo33bcdedca222babao........",
        "........nxwxwxwn33333rutttsr3333nxxwwwo33bccdcca222babao........",
        ".........oooooon11111rttttsr11111ooooo233dccccba222babao........",
        "..............n444444rutttsr3333332acb2333aaaaa2221babao........",
        "..............ooo3333rttttsroooooooacb233333b222211babao........",
        "................ooooorttsssr.n4332o.acb33322b22221babao.........",
        "................n4321rttsssr.n4321o..acb3222a2221baao...........",
        "...............n4321oadcccba.n4321o...acb2222211baao............",
        "...............n3321oabbbbaa.n4321o....acb22211bao..............",
        ".............nyzzyxwoooooooo.n3321o.....acb221bao...............",
        "...........nnyzzyyxwo......nyzzyyxwwo....acb1bao................",
        "..........nyzyyyxxxwo.....nyzzyyyxxwwo....acbbao................",
        "..........nxyyyxxxwwo.....nxyyyyxxxwwo.....acbao................",
        "..........ooooooooooo.....nxxxxxxwwwwo......abo.................",
        "............kkkkhhhhhhhhhhoooooooooooohhhhhhhohhhhhhhkkkk.......",
        "................kkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkk...........",
        "................................................................",
    )

    val GRID_32: List<String> = listOf(
        "..............rrrr..............",
        ".............rtuuttrr...........",
        "............rcbrrsssr...........",
        "..........nnnnoo...rr...........",
        "........nn445333221o............",
        ".......n445433cccbbbo...........",
        "......adddcccc222111o...........",
        "......n3222222vvvvv1o...........",
        "......n3dvvecvvvv2c1o...........",
        "......n3bvvcbv222111o...........",
        "......n3444444222111o...........",
        "......n3313131212111o...........",
        "......n3333332cccbbbo...........",
        "......acddccccooosrro...........",
        ".......abbbbbbotsnnnoo..........",
        "....rruutttttttnn4453oo.........",
        ".rrrtsrn222222n45333221o........",
        "rtn4453n344453adccaaaaaaaao.....",
        "run4332n344443n33adccccccbao....",
        "rtadccbn333343acbad22cb22bao....",
        "rsn3321n2233322aaad2bdcb3bao....",
        "rran31on112222211ad4bdea2bao....",
        "..nzyxoadddywccnzyo4beea2bao....",
        "..nyxwon444uts3nyxo3bcca2bao....",
        "...ooon4444tts33ooc2dccb1bao....",
        "......ooooottsoooac232b21bao....",
        ".......n32odcbn32oac2221bao.....",
        ".....nyzyxoooon32o.ac21bao......",
        "....nyzyyxwo.nyzyyxwacbao.......",
        "....oooooooo.nxyyxxwoabo........",
        ".............oooooooo.o.........",
        ".....kkhhhhhhhhhhhhhhhhhhkk.....",
    )
}
