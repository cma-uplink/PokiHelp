package app.pokihelp.core.designsystem.mascot

import kotlin.random.Random

/**
 * Everything the mascot says, written by hand in one place so it can be edited and later translated. A line never replaces a number
 * or a verdict, and none carries a digit or a percent sign. Each tip names a feature that exists on its screen.
 */
object MascotLines {
    val all: Map<MascotMoment, List<String>> = mapOf(
        MascotMoment.CALC_KO to listOf("Clean knockout. Nice swing.", "One hit and it's done.", "That lands. Lantern's bright.", "Down in one. Well scouted."),
        MascotMoment.CALC_COIN_FLIP to listOf("Coin flip. Hold the light up.", "Could go either way. Steady now.", "Close call. Keep the lantern high.", "A knife's edge. Stay sharp."),
        MascotMoment.CALC_WORRIED to listOf("They'd get there first. Careful.", "You're slow here. Plan around it.", "This one's a long road. Stay sharp.", "Hold on. Look for a faster way."),
        MascotMoment.CALC_WALLED to listOf("It barely notices that hit.", "Solid wall. Try another path.", "Not a scratch. Try another move.", "That one bounces right off."),
        MascotMoment.GRADE_PROUD to listOf("Your team's sturdy. Nice.", "Strong squad. I'd follow it.", "Well built. The light's steady.", "That's a team worth carrying."),
        MascotMoment.GRADE_WORRIED to listOf("This team needs some work.", "A few gaps in the dark. We'll fix them.", "No worries. Check what's left to do.", "Rough start. It can still shine."),
        MascotMoment.WEAKNESS to listOf("Careful. One type could trouble you.", "I see a weak spot. Look here.", "A shared weakness. Shine a light on it.", "That gap is wide. Cover it."),
        MascotMoment.SCOUTING to listOf("Scouting their team now.", "Hold still. Reading the sheet.", "Looking for what they're hiding.", "Lantern's out. Scanning."),
        MascotMoment.WIN to listOf("We did it. Great battle.", "Victory. Well played.", "That's a win. Lantern's blazing.", "Nice. Ready for the next one."),
        MascotMoment.LOSS to listOf("That one stings. Next one.", "Shake it off. We learn.", "Rough battle. Light the way again.", "Chin up. The next one's yours."),
        MascotMoment.HELLO to listOf("Hello, trainer. Ready to scout?", "Good to see you. Lantern's lit.", "Hello again. Let's find an edge.", "Welcome back. The path's clear."),
        MascotMoment.GOOD_NIGHT to listOf("Late already. Don't forget to rest.", "The night's quiet. Still scouting?", "Yawn. My lantern's getting low.", "Go easy tonight. Battles keep."),
        MascotMoment.NEW_DATA to listOf("Fresh meta just landed.", "New data came in. Take a look.", "The scouts brought news.", "Something's changed out there."),
    )

    val tips: Map<MascotScreen, List<String>> = mapOf(
        MascotScreen.CALC to listOf(
            "Show the rolls lists every damage roll.",
            "Use the swap button to flip attacker and defender.",
            "Compare keeps one calc as A, so you can change the other.",
            "Field holds weather, terrain and screens.",
            "Reverse works backwards from the result you want.",
            "Save keeps a calc until you delete it.",
        ),
        MascotScreen.TEAM to listOf(
            "Suggest picks a Pokémon for an empty slot.",
            "Tips for this slot spot what a build is missing.",
            "Score details explains the team grade.",
            "Left to do lists what the team still misses.",
        ),
        MascotScreen.TRACKER to listOf(
            "Paste their team to fill in what the sheet shows.",
            "Live calcs show what each side's hits would do.",
            "Best of three keeps what you saw for the next game.",
            "Pick their lead before you start.",
            "Save to the match log when the battle ends.",
        ),
        MascotScreen.HOME to listOf(
            "Search finds Pokémon, moves, abilities and items.",
            "Paste team brings in a Showdown team.",
            "Meta now shows what's popular.",
            "The type chart is one tap away.",
            "The My season card opens your season goals.",
        ),
        MascotScreen.EMPTY to listOf(
            "Your teams stay on this phone.",
            "Nothing was changed. Take a breath.",
            "Check the spelling, or clear the filters.",
            "Try again in a moment. I'll wait.",
        ),
    )

    /** A random line for [moment], never the same as [last] (a one-line moment has nothing else to pick). */
    fun line(moment: MascotMoment, random: Random, last: String?): String = pick(all.getValue(moment), random, last)

    fun tip(screen: MascotScreen, random: Random, last: String?): String = pick(tips.getValue(screen), random, last)

    private fun pick(options: List<String>, random: Random, last: String?): String =
        options.filter { it != last }.ifEmpty { options }.random(random)
}
