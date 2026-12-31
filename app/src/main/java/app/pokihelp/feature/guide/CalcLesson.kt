package app.pokihelp.feature.guide

import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.art.IconMeaning

internal val calcLesson = Lesson(
    LESSON_CALC, "Calc", "How much one hit does", IconMeaning.Calc,
    listOf(
        GuideCard("The Calc tab", "Works out how much one hit does. Answer three questions from top to bottom.", GuidePage.CALC, TourSpot.CalcTab),
        GuideCard("Who attacks?", "Choose the Pokémon. It comes with a common set. Tap Edit set to change it.", GuidePage.CALC, TourSpot.CalcAttacker),
        GuideCard("With which move?", "Choose the attack. A move that needs to know more, like Beat Up or Counter, asks for it right here.", GuidePage.CALC, TourSpot.CalcMove),
        GuideCard("Who gets hit?", "Choose the target. Its set counts too. Swap lets it hit back.", GuidePage.CALC, TourSpot.CalcDefender),
        GuideCard("The answer", "The part of its HP the hit takes, from the lowest to the highest roll, and how many hits it needs.", GuidePage.CALC, TourSpot.CalcResult),
        GuideCard("Survive / KO", "The other way round. Say what must happen, and it finds the Stat Points for it.", GuidePage.CALC, TourSpot.CalcReverse),
    ),
)
