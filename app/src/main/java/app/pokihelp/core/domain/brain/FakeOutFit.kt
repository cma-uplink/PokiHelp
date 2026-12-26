package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.damage.FakeOutStop
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.domain.damage.QUICK_GUARD
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.fakeOutStop

/**
 * Fake Out from the brain's side: [fakeOutStop] read off two [Member]s and their teams. One place for the Battle plan's lead, its
 * "Fake Out pressure" line and the match notes.
 */

/**
 * Why [faker]'s Fake Out fails on [target] on its own (Ghost, its own Armor Tail-type ability or Psychic Surge, Inner Focus, Shield
 * Dust, Covert Cloak), or null.
 */
fun fakeOutStopOn(faker: Member, target: Member): FakeOutStop? {
    val ownTerrain = if (FIELD_SETTER_ABILITIES[target.ability] == FieldKind.PSYCHIC) Terrain.PSYCHIC else Terrain.NONE
    return fakeOutStop(faker.ability, target.types, target.ability, target.slot.item, targetGrounded = target.grounded, terrain = ownTerrain)
}

/**
 * The Pokémon on [theirs] that stops [faker]'s Fake Out on its partner while it is beside it: an Armor Tail, Queenly Majesty or
 * Dazzling holder, a Psychic Terrain setter (the partner on the ground), or a Quick Guard user. Null when none does.
 */
fun fakeOutSideStop(faker: Member, theirs: List<Member>): Member? = theirs.firstOrNull { t ->
    t.ability in PRIORITY_BLOCKERS && fakeOutStop(faker.ability, emptyList(), null, null, targetAllyAbility = t.ability) != null ||
        FIELD_SETTER_ABILITIES[t.ability] == FieldKind.PSYCHIC ||
        QUICK_GUARD in t.moveIds
}

/** The foes in [theirs] some Fake Out user in [mine] makes flinch on its own terms ([fakeOutStopOn] is null for one of them). */
fun fakeOutTargets(mine: List<Member>, theirs: List<Member>): List<Member> {
    val fakers = mine.filter { Role.FAKE_OUT in it.roles }
    return theirs.filter { t -> fakers.any { fakeOutStopOn(it, t) == null } }
}

/**
 * What Fake Out from [mine] is worth into [theirs], 0 to 1: the share of their Pokémon it makes flinch ([fakeOutTargets]), halved
 * when their team holds something that stops it beside any of them ([fakeOutSideStop]). 0 with no Fake Out user or no foes.
 */
fun fakeOutWorth(mine: List<Member>, theirs: List<Member>): Double {
    val fakers = mine.filter { Role.FAKE_OUT in it.roles }
    if (fakers.isEmpty() || theirs.isEmpty()) return 0.0
    val share = fakeOutTargets(fakers, theirs).size.toDouble() / theirs.size
    return if (fakers.all { fakeOutSideStop(it, theirs) != null }) share / 2 else share
}
