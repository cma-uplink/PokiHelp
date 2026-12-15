package app.pokihelp.core.domain.pro

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.slotStats

/** Test-local battle fixtures (never the bundled meta assets). */
object ProFixtures {
    val data = RealData.data

    val usage = format(
        mon(
            "garchomp", 1, 0.3,
            items = listOf(Share("lifeorb", 0.4), Share("choicescarf", 0.3), Share("focussash", 0.2), Share("", 0.05)),
            abilities = listOf(Share("roughskin", 0.8), Share("sandveil", 0.2)),
            moves = listOf(Share("earthquake", 0.95), Share("dragonclaw", 0.8), Share("protect", 0.6), Share("rockslide", 0.5), Share("stoneedge", 0.3)),
            spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 0.5), SpreadShare("Adamant:32/32/2/0/0/0", 0.3), SpreadShare("Jolly:10/32/0/0/0/24", 0.1)),
        ).copy(otherItems = 0.05, otherSpreads = 0.1),
        mon(
            "kingambit", 2, 0.25,
            items = listOf(Share("blackglasses", 0.3), Share("assaultvest", 0.2), Share("lifeorb", 0.1), Share("sitrusberry", 0.1), Share("leftovers", 0.1),
                Share("focussash", 0.05), Share("lumberry", 0.05), Share("chopleberry", 0.05)),
            abilities = listOf(Share("defiant", 0.6), Share("supremeoverlord", 0.35), Share("pressure", 0.05)),
            moves = listOf(Share("kowtowcleave", 0.95), Share("suckerpunch", 0.9), Share("protect", 0.8), Share("ironhead", 0.6)),
            spreads = listOf(
                SpreadShare("Adamant:32/32/0/0/2/0", 0.3), SpreadShare("Adamant:32/32/2/0/0/0", 0.15), SpreadShare("Adamant:20/32/14/0/0/0", 0.1),
                SpreadShare("Brave:32/32/0/0/2/0", 0.1), SpreadShare("Adamant:32/32/0/0/0/2", 0.05), SpreadShare("Jolly:2/32/0/0/0/32", 0.05),
                SpreadShare("Adamant:16/32/0/0/18/0", 0.05), SpreadShare("Careful:32/32/0/0/2/0", 0.05),
            ),
        ).copy(otherItems = 0.05, otherSpreads = 0.15),
        mon(
            "incineroar", 3, 0.2, items = listOf(Share("sitrusberry", 0.6), Share("safetygoggles", 0.4)),
            abilities = listOf(Share("intimidate", 1.0)), moves = listOf(Share("fakeout", 0.95), Share("flareblitz", 0.8), Share("partingshot", 0.7), Share("knockoff", 0.6)),
            spreads = listOf(SpreadShare("Careful:32/2/0/0/32/0", 1.0)),
        ),
        mon("charizard", 4, 0.1, items = listOf(Share("choicespecs", 1.0)), abilities = listOf(Share("solarpower", 1.0)),
            moves = listOf(Share("heatwave", 1.0), Share("protect", 0.5)), spreads = listOf(SpreadShare("Timid:2/0/0/32/0/32", 1.0))),
        mon("charizardmegay", 5, 0.1, base = "charizard", items = listOf(Share("charizarditey", 1.0)), abilities = listOf(Share("drought", 1.0)),
            moves = listOf(Share("heatwave", 1.0), Share("protect", 0.7)), spreads = listOf(SpreadShare("Modest:2/0/0/32/0/32", 1.0))),
    )

    fun slot(species: String, ability: String, item: String?, nature: Nature, sp: Stats, vararg moves: String) =
        TeamSlot(species, ability, item, nature, sp, moves.toList() + List(4 - moves.size) { null })

    /** My Pokémon at [hpPercent] of its real max HP. */
    fun my(slot: TeamSlot, hpPercent: Int = 100, firstTurnOut: Boolean = false, protectedLastTurn: Boolean = false): MyMon {
        val max = slotStats(data, slot)!!.hp
        return MyMon(slot, false, maxOf(1, max * hpPercent / 100), max, firstTurnOut = firstTurnOut, protectedLastTurn = protectedLastTurn)
    }

    val incineroar = slot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 2, 0, 0, 32, 0), "fakeout", "flareblitz", "knockoff", "protect")
    val kingambit = slot("kingambit", "defiant", "blackglasses", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "kowtowcleave", "suckerpunch", "protect", "ironhead")
    val garchomp = slot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "earthquake", "dragonclaw", "rockslide", "protect")
    val talonflame = slot("talonflame", "galewings", "sharpbeak", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), "bravebird", "flareblitz", "tailwind", "protect")
    val dragapult = slot("dragapult", "clearbody", "choiceband", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), "dragonclaw", "uturn", "suckerpunch", "protect")
    val rotom = slot("rotomwash", "levitate", "sitrusberry", Nature.MODEST, Stats(32, 0, 0, 32, 2, 0), "hydropump", "voltswitch", "thunderwave", "protect")
}
