package app.pokihelp.feature.guide

import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.ui.Routes

/** The example pages' own addresses. The shell treats each as the page it [standsFor]: the same bars, title and width. */
internal object GuideRoutes {
    const val BUILD = "guide/build"
    const val TYPES = "guide/types"
    const val TEAM = "guide/team"
    const val POKEMON = "guide/pokemon"
    private val REAL = mapOf(BUILD to Routes.BUILD, TYPES to Routes.TYPE_CHART, TEAM to Routes.TEAM, POKEMON to Routes.POKEMON)
    val ALL: Set<String> get() = REAL.keys

    /** The tab lit on an example page, where the real page is usually opened from; null for any other route. */
    fun tabOf(route: String?): String? = when (route) {
        BUILD, TEAM -> Routes.TEAMS
        POKEMON -> Routes.DEX
        TYPES -> Routes.HOME
        else -> null
    }

    /** The real page's route for an example page's; any other route is itself. */
    fun standsFor(route: String): String = REAL[route] ?: route
}

/**
 * What a card stands over. The tabs are the app's real pages, opened as a fresh copy on top of the user's own; the rest are the real pages
 * too, but with the example ([GuideExample]) in place of the user's team, so no lesson can change anything of theirs.
 */
enum class GuidePage(val route: String) {
    HOME(Routes.HOME), DEX(Routes.DEX), CALC(Routes.CALC), TEAMS(Routes.TEAMS), META(Routes.META), META_TIERS(Routes.META), META_TEAMS(Routes.META),
    BUILD_START(GuideRoutes.BUILD), BUILD_SET(GuideRoutes.BUILD), BUILD_SPEED(GuideRoutes.BUILD), BUILD_STOPS(GuideRoutes.BUILD), BUILD_HELP(GuideRoutes.BUILD),
    BUILD_OWN(GuideRoutes.BUILD), BUILD_SUPPORT(GuideRoutes.BUILD), BUILD_GAPS(GuideRoutes.BUILD), BUILD_DONE(GuideRoutes.BUILD), TYPES(GuideRoutes.TYPES),
    TEAM_EMPTY(GuideRoutes.TEAM), TEAM_SUMMARY(GuideRoutes.TEAM), TEAM_DEFENSE(GuideRoutes.TEAM), TEAM_OFFENSE(GuideRoutes.TEAM), TEAM_THREATS(GuideRoutes.TEAM),
    TEAM_SPEED(GuideRoutes.TEAM), TEAM_DAMAGE(GuideRoutes.TEAM),
    SLOT_PINSIR(GuideRoutes.TEAM), SLOT_WHIMSICOTT(GuideRoutes.TEAM), SLOT_INCINEROAR(GuideRoutes.TEAM), SLOT_GARCHOMP(GuideRoutes.TEAM), SLOT_MILOTIC(GuideRoutes.TEAM),
    NATURES(GuideRoutes.TEAM),
    POKEMON_STATS(GuideRoutes.POKEMON), POKEMON_SPREAD(GuideRoutes.POKEMON), POKEMON_USAGE(GuideRoutes.POKEMON), POKEMON_MATCHUPS(GuideRoutes.POKEMON),
    ;

    /** Shown with the example, never with something of the user's. */
    val example: Boolean get() = route in GuideRoutes.ALL
}

/** One card: a [title], one to three short sentences, the [page] it opens and the one control ([spot]) it is about. */
data class GuideCard(val title: String, val body: String, val page: GuidePage, val spot: TourSpot)

/** A lesson. [id] is saved once it is finished, so it never changes. [then]: the lesson its last card leads to. */
data class Lesson(val id: String, val title: String, val caption: String, val icon: IconMeaning, val cards: List<GuideCard>, val then: String? = null)

internal const val LESSON_WAY = "way"
internal const val LESSON_BUILD = "build"
internal const val LESSON_HAND = "hand"
internal const val LESSON_IMPROVE = "improve"
internal const val LESSON_BASICS = "basics"
internal const val LESSON_DEX = "dex"
internal const val LESSON_CALC = "calc"

private val findYourWay = Lesson(
    LESSON_WAY, "Find your way", "Tabs, search, help and settings", IconMeaning.Home,
    listOf(
        GuideCard("Home", "Your teams, a daily quiz, what you did last and what changed in the game. The app opens here.", GuidePage.HOME, TourSpot.HomeTab),
        GuideCard("Dex", "Every Pokémon, move, ability and item. Look something up here.", GuidePage.HOME, TourSpot.DexTab),
        GuideCard("Calc", "How much damage a move does to a foe.", GuidePage.HOME, TourSpot.CalcTab),
        GuideCard("Teams", "Your saved teams. Make a new one here, by hand or with help.", GuidePage.HOME, TourSpot.TeamsTab),
        GuideCard("Meta", "What other players use now, and the teams that win tournaments.", GuidePage.HOME, TourSpot.MetaTab),
        GuideCard("Search", "Finds any Pokémon, move, item or page. Part of a name is enough.", GuidePage.HOME, TourSpot.Search),
        GuideCard("All tools", "The small tools live here: type chart, stat tiers, counters, battle tracker and more.", GuidePage.HOME, TourSpot.AllTools),
        GuideCard("Settings", "Dark mode, sounds, backup and alerts. This guide is there too, under Guide.", GuidePage.HOME, TourSpot.Settings),
        GuideCard("The question mark", "Not sure what a page shows? This button at the top explains it. A tap on an underlined word tells you what that word means.", GuidePage.DEX, TourSpot.Help),
        GuideCard("Your first team", "Build asks for a Pokémon you like and finds a team around it. The next lesson shows how.", GuidePage.TEAMS, TourSpot.BuildButton),
    ),
    then = LESSON_BUILD,
)

private val buildATeam = Lesson(
    LESSON_BUILD, "Build a team around a Pokémon", "From the first pick to a saved team", IconMeaning.BestSix,
    listOf(
        GuideCard("Start here", "On Teams, tap Build. The app then helps you find five partners for one Pokémon.", GuidePage.TEAMS, TourSpot.BuildButton),
        GuideCard("Who is it about?", "Search a Pokémon you like, or pick one from the list. One that most players bring as its Mega, such as Charizard, comes with its Mega Stone.", GuidePage.BUILD_START, TourSpot.BuilderSearch),
        GuideCard("Limits", "Pick a style, use only Pokémon you own, or leave some out. You can skip this.", GuidePage.BUILD_START, TourSpot.BuilderLimits),
        GuideCard("No idea yet?", "Build me a strong team needs no Pokémon. It shows complete teams to choose from.", GuidePage.BUILD_START, TourSpot.BuilderNext),
        GuideCard("Seven steps", "Our example is Mega Pinsir. Each step asks one question. Tap a step you have seen to go back to it.", GuidePage.BUILD_SET, TourSpot.BuilderSteps),
        GuideCard("The six places", "Your team fills up here. Tap a partner to take it out again.", GuidePage.BUILD_SET, TourSpot.BuilderSix),
        GuideCard("Its set", "The app starts with a good set: item, ability, nature and four moves. Change picks another Pokémon.", GuidePage.BUILD_SET, TourSpot.BuilderMain),
        GuideCard("Lock what you like", "Tap a move, the item or the nature to lock it. A locked part never changes, whatever the app suggests.", GuidePage.BUILD_SET, TourSpot.BuilderLocks),
        GuideCard("Edit the set", "Opens the full set if you want other moves, another item or other Stat Points.", GuidePage.BUILD_SET, TourSpot.BuilderEditSet),
        GuideCard("What it does", "A check is a strength, an exclamation mark is something to watch. The numbers come from real damage calcs.", GuidePage.BUILD_SET, TourSpot.BuilderJob),
        GuideCard("The speed plan", "Who moves first often wins. Tailwind makes your side faster, Trick Room lets the slow move first. Advised is what fits best.", GuidePage.BUILD_SPEED, TourSpot.BuilderSpeed),
        GuideCard("What stops it", "The types that hurt it, and the popular Pokémon that bring them. Your partners must answer these.", GuidePage.BUILD_STOPS, TourSpot.BuilderStops),
        GuideCard("Who helps: the best pick", "The partner that solves the most. Once the team has three, the one that adds most points. Under the name you see how it helps.", GuidePage.BUILD_HELP, TourSpot.BuilderBest),
        GuideCard("Why this one", "The top reasons come first; tap More for the rest. A red mark says what it can't do. Read both before you add it.", GuidePage.BUILD_HELP, TourSpot.BuilderWhy),
        GuideCard("Not for me", "Don't like it or don't own it? Say so and the next best one takes its place.", GuidePage.BUILD_HELP, TourSpot.BuilderNotForMe),
        GuideCard("Also good", "Others that help in another way, and when they are the better choice. Tap one to compare it with the best pick.", GuidePage.BUILD_HELP, TourSpot.BuilderAlso),
        GuideCard("Pick by hand", "You want a certain Pokémon? Pick any one here, owned or not. The app tells you how it fits first.", GuidePage.BUILD_HELP, TourSpot.BuilderOwn),
        GuideCard("An honest verdict", "Great fit, works with a catch, or risky, with the reasons. You can always add it anyway.", GuidePage.BUILD_OWN, TourSpot.BuilderVerdict),
        GuideCard("Support", "The helper jobs: who sets Tailwind, who keeps your main Pokémon safe. Choose one as before.", GuidePage.BUILD_SUPPORT, TourSpot.BuilderBest),
        GuideCard("Fill the gaps", "What the team still can't answer. Each line is a foe or an attack nobody handles yet.", GuidePage.BUILD_GAPS, TourSpot.BuilderGaps),
        GuideCard("Next or Skip", "The right button goes on to the next step. It says Skip while you have not chosen anybody.", GuidePage.BUILD_GAPS, TourSpot.BuilderNext),
        GuideCard("Finish it for me", "Use this on any step. It keeps what you chose and fills the rest. It can take a while.", GuidePage.BUILD_GAPS, TourSpot.BuilderFinish),
        GuideCard("The finished teams", "Up to three teams that play differently. Sometimes a fourth, Surprise: a plan few expect, with its turns, its cost and what stops it.", GuidePage.BUILD_DONE, TourSpot.FinishedTeams),
        GuideCard("The grade", "S is best, then A, B, C and D. It counts how the team does against the most used Pokémon, also once its plan is running.", GuidePage.BUILD_DONE, TourSpot.FinishedGrade),
        GuideCard("How it plays", "Who to start with, how many top Pokémon it can answer, and the risk that is left.", GuidePage.BUILD_DONE, TourSpot.FinishedWhy),
        GuideCard("Save it", "Save team puts it in your Teams tab. You can change everything later. This example is not saved.", GuidePage.BUILD_DONE, TourSpot.BuilderNext),
    ),
)

private val byHand = Lesson(
    LESSON_HAND, "Make a team by hand", "Pick six and set up each one", IconMeaning.Add,
    listOf(
        GuideCard("New team", "Makes an empty team and opens it. Nothing is saved while you only look at this guide.", GuidePage.TEAMS, TourSpot.NewTeam),
        GuideCard("Your first Pokémon", "Opens the list of Pokémon. The best fits come first once you have a few. Below it are proven cores, and fun techs with what to do each turn.", GuidePage.TEAM_EMPTY, TourSpot.AddFirst),
        GuideCard("The set editor", "This opens for each Pokémon. Change swaps it, Calc shows its damage, Mega gives it its Mega Stone.", GuidePage.SLOT_PINSIR, TourSpot.SlotHead),
        GuideCard("Ability", "A power that is always on. Tap the one you want.", GuidePage.SLOT_PINSIR, TourSpot.SlotAbility),
        GuideCard("Item", "One item each, and no item twice on a team. The list shows what others use most.", GuidePage.SLOT_PINSIR, TourSpot.SlotItem),
        GuideCard("Nature", "Raises one stat and lowers another by 10%. Tap it for the table.", GuidePage.SLOT_PINSIR, TourSpot.SlotNature),
        GuideCard("The nature table", "The row is the stat that goes up, the column the stat that goes down. Tap a name to choose it.", GuidePage.NATURES, TourSpot.NatureTable),
        GuideCard("Moves", "Four moves. Tap one to change it. The lock keeps it when the app suggests changes.", GuidePage.SLOT_PINSIR, TourSpot.SlotMoves),
        GuideCard("Stat Points", "66 points in all, at most 32 in one stat. Tap a stat to give it points.", GuidePage.SLOT_PINSIR, TourSpot.SlotPoints),
        GuideCard("Not sure?", "Tune this set can fill in the most used set, or spread the points for a goal you pick.", GuidePage.SLOT_PINSIR, TourSpot.SlotTune),
        GuideCard("Six places", "Back on the team, tap an empty place to add the next one. Drag to change the order.", GuidePage.TEAM_SUMMARY, TourSpot.TeamSix),
        GuideCard("The grade", "With six Pokémon your team gets a grade. Every change is saved by itself.", GuidePage.TEAM_SUMMARY, TourSpot.TeamGrade),
    ),
)

private val improve = Lesson(
    LESSON_IMPROVE, "Read and improve your team", "Grade, tabs and what to fix", IconMeaning.Teams,
    listOf(
        GuideCard("The team page", "This is an example team. Tap a Pokémon to open its set.", GuidePage.TEAM_SUMMARY, TourSpot.TeamSix),
        GuideCard("Six tabs", "Each tab answers one question about your team. Swipe to go to the next.", GuidePage.TEAM_SUMMARY, TourSpot.TeamTabs),
        GuideCard("The grade", "What the letter means, and the weakest part of your team. Tap it to see every part.", GuidePage.TEAM_SUMMARY, TourSpot.TeamGrade),
        GuideCard("The short answers", "Good, or something to look at, like attackers that are all physical. Further down you see the game plan, and a fun tech if one helps your team.", GuidePage.TEAM_SUMMARY, TourSpot.TeamChecks),
        GuideCard("Defense", "How many of your six are weak to each type, the worst first. Under them, How to fix names the best swaps, and you see the types nobody can switch into.", GuidePage.TEAM_DEFENSE, TourSpot.TeamDefense),
        GuideCard("Offense", "The number is how many of your six carry a super effective move for that type. Red means nobody does, and those come first. Tap one for the best move to change.", GuidePage.TEAM_OFFENSE, TourSpot.TeamOffense),
        GuideCard("Threats", "How many popular Pokémon your team beats one against one. Those nobody beats come first, then those only one of yours beats. Fix shows the best changes.", GuidePage.TEAM_THREATS, TourSpot.TeamThreats),
        GuideCard("Speed", "Your six and the foes from fast to slow. Conditions above it adds Tailwind, Trick Room and more. If you are too slow, Fix shows how to move first more often.", GuidePage.TEAM_SPEED, TourSpot.TeamSpeed),
        GuideCard("Damage", "Pick one of yours and a foe. Under them you see what each attack does, both ways.", GuidePage.TEAM_DAMAGE, TourSpot.TeamDamage),
        GuideCard("Improve this team", "Tap what you want: a better team, one that beats the top Pokémon, or better sets for the same six. You see every change worth a point or more and tick what you like.", GuidePage.TEAM_SUMMARY, TourSpot.TeamImprove),
    ),
)

private val basics = Lesson(
    LESSON_BASICS, "Pokémon basics", "Types, stats, items and doubles", IconMeaning.Rules,
    listOf(
        GuideCard("Types", "Every Pokémon has one or two types, and every attack has one. Here Bug and Flying are picked: Mega Pinsir.", GuidePage.TYPES, TourSpot.TypePicker),
        GuideCard("×2 is double", "Attacks of these types do double damage to it. If both its types are weak, it is ×4.", GuidePage.TYPES, TourSpot.TypeDouble),
        GuideCard("×½ is half", "These types do half damage. It can take such an attack well.", GuidePage.TYPES, TourSpot.TypeHalf),
        GuideCard("×0 is nothing", "These attacks do nothing at all. Bring it in when you expect one.", GuidePage.TYPES, TourSpot.TypeZero),
        GuideCard("Same-type bonus", "A Pokémon's own types are here. Its attacks of those types do 1.5 times the damage.", GuidePage.POKEMON_STATS, TourSpot.PokemonTypes),
        GuideCard("Mega Evolution", "Holding its Mega Stone, it can change once in a battle: new stats, often another type or ability. One Mega each battle.", GuidePage.POKEMON_STATS, TourSpot.PokemonForms),
        GuideCard("The six stats", "HP is how much it can take. Attack and Defense count for physical moves, Sp. Atk and Sp. Def for special ones. Speed decides who moves first.", GuidePage.POKEMON_STATS, TourSpot.PokemonStats),
        GuideCard("Abilities", "A power that works by itself. Tap one to read what it does.", GuidePage.POKEMON_STATS, TourSpot.PokemonAbility),
        GuideCard("Stat Points", "You have 66 points, at most 32 in one stat. Put them where its job is: hit hard, be fast or last long.", GuidePage.POKEMON_SPREAD, TourSpot.PokemonSpread),
        GuideCard("Natures", "A nature makes one stat 10% higher and one 10% lower. Lower a stat it does not use.", GuidePage.NATURES, TourSpot.NatureTable),
        GuideCard("Items", "Each Pokémon holds one. Focus Sash lets it live through one hit from full HP.", GuidePage.SLOT_WHIMSICOTT, TourSpot.SlotItem),
        GuideCard("Two against two", "In doubles some moves hit both foes, such as Rock Slide. Each then takes a quarter less. Earthquake hits your partner too.", GuidePage.SLOT_GARCHOMP, TourSpot.SlotMoves),
        GuideCard("Fake Out", "Makes a foe miss its turn, but only on the user's first turn. Your partner acts freely.", GuidePage.SLOT_INCINEROAR, TourSpot.SlotMoves),
        GuideCard("Protect", "Blocks attacks for one turn while your partner acts. Used twice in a row it often fails.", GuidePage.SLOT_MILOTIC, TourSpot.SlotMoves),
        GuideCard("Tailwind and Trick Room", "Tailwind doubles your side's Speed for four turns. Trick Room lets the slowest move first for five.", GuidePage.BUILD_SPEED, TourSpot.BuilderSpeed),
        GuideCard("Who moves first?", "The faster one, unless a move has priority: Fake Out and Quick Attack go before normal moves.", GuidePage.TEAM_SPEED, TourSpot.TeamSpeed),
        GuideCard("Bring 4 of 6", "You see the other team first, then choose four of your six. Two start and two wait.", GuidePage.TEAM_SUMMARY, TourSpot.TeamSix),
    ),
)

private val dexAndMeta = Lesson(
    LESSON_DEX, "Dex and meta", "Look things up, see what others use", IconMeaning.Dex,
    listOf(
        GuideCard("Four lists, and codes", "Pokémon, moves, abilities and items each have a list. Codes has the free gift codes for the game, ready to copy.", GuidePage.DEX, TourSpot.DexTabs),
        GuideCard("Search the list", "Type a name, or words such as \"fire\" to see all Fire types.", GuidePage.DEX, TourSpot.DexSearch),
        GuideCard("Sort and filter", "Sort by a stat, filter by type, ability or move, or show other forms.", GuidePage.DEX, TourSpot.DexFilters),
        GuideCard("Hold for a quick look", "Hold any Pokémon in a list to see its weaknesses, usual set and stats.", GuidePage.DEX, TourSpot.DexRow),
        GuideCard("A Pokémon's page", "Stats, how players use it, its matchups and its moves. Tap a tab or swipe.", GuidePage.POKEMON_STATS, TourSpot.PokemonTabs),
        GuideCard("Usage", "How often it is played, with the moves, items and partners players choose.", GuidePage.POKEMON_USAGE, TourSpot.PokemonUsage),
        GuideCard("Matchups", "Which types hurt it, which popular Pokémon it beats, and who threatens it.", GuidePage.POKEMON_MATCHUPS, TourSpot.PokemonMatchups),
        GuideCard("The meta", "The most used Pokémon now, first on top. The meta is what you will meet most.", GuidePage.META, TourSpot.MetaUsage),
        GuideCard("Tiers", "The same list in groups. S holds the ones you meet the most.", GuidePage.META_TIERS, TourSpot.MetaTiers),
        GuideCard("Tournament teams", "Teams that did well. Find the ones with or without a Pokémon, copy one, or plan against it.", GuidePage.META_TEAMS, TourSpot.MetaTeams),
    ),
)

/** Every lesson, in the order of the Guide page. */
val LESSONS: List<Lesson> = listOf(findYourWay, buildATeam, byHand, improve, basics, dexAndMeta, calcLesson)

internal fun lessonById(id: String?): Lesson? = LESSONS.firstOrNull { it.id == id }

/** "3 of 9", on every card. */
internal fun stepText(index: Int, total: Int): String = "${index + 1} of $total"
