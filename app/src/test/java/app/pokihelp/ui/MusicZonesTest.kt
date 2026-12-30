package app.pokihelp.ui

import app.pokihelp.core.audio.MusicZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicZonesTest {
    @Test fun eachAreaHasItsMusic() {
        for (r in listOf(Routes.HOME, Routes.DEX, Routes.SEARCH, Routes.SETTINGS, Routes.SOUNDS)) assertEquals(r, MusicZone.Town, musicZoneOf(r))
        for (r in listOf(Routes.TEAMS, Routes.TEAM, Routes.BUILD, Routes.CALC, Routes.META)) assertEquals(r, MusicZone.Workshop, musicZoneOf(r))
        for (r in listOf(Routes.PLANNER, Routes.MATCHES, Routes.TRACKER, Routes.DRILLS)) assertEquals(r, MusicZone.Battle, musicZoneOf(r))
    }

    @Test fun aPageOpenedFromEverywhereKeepsTheMusic() { for (r in listOf(Routes.POKEMON, Routes.MOVE, Routes.RULES, null)) assertNull(r, musicZoneOf(r)) }
}
