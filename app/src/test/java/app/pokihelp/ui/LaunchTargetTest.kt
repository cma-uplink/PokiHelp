package app.pokihelp.ui

import android.content.Intent
import app.pokihelp.core.notify.NotifyKind
import app.pokihelp.core.notify.requestCodeOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchTargetTest {
    private fun at(action: String?, team: String? = null, threat: String? = null, flags: Int = 0, speciesOf: String? = null) = LaunchTarget.fromLaunch(action, flags, team, threat, speciesOf)

    @Test fun eachActionGivesItsTarget() {
        assertEquals(LaunchTarget.UpdateDialog(), at(LaunchTarget.ACTION_UPDATE))
        assertEquals(LaunchTarget.Meta, at(LaunchTarget.ACTION_META))
        assertEquals(LaunchTarget.Regulation, at(LaunchTarget.ACTION_REGULATION))
        assertEquals(LaunchTarget.Team("t-1", "kingambit"), at(LaunchTarget.ACTION_TEAM, "t-1", "kingambit"))
        assertEquals(LaunchTarget.Team("t-1", null), at(LaunchTarget.ACTION_TEAM, "t-1"))
    }

    @Test fun theUpdateTapKeepsItsVersion() {
        assertEquals(LaunchTarget.UpdateDialog(1900), LaunchTarget.fromLaunch(LaunchTarget.ACTION_UPDATE, 0, null, null, versionCode = 1900))
        assertEquals(LaunchTarget.UpdateDialog(null), LaunchTarget.fromLaunch(LaunchTarget.ACTION_UPDATE, 0, null, null, versionCode = 0))
    }

    @Test fun actionsRoundTrip() {
        for (t in listOf(LaunchTarget.UpdateDialog(), LaunchTarget.Meta, LaunchTarget.Regulation, LaunchTarget.Team("t", null))) {
            assertEquals(t, at(LaunchTarget.actionOf(t), "t"))
        }
    }

    @Test fun reopeningFromRecentsIsIgnored() {
        val history = Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY
        assertNull(at(LaunchTarget.ACTION_UPDATE, flags = history))
        assertNull(at(LaunchTarget.ACTION_TEAM, "t-1", flags = history or Intent.FLAG_ACTIVITY_NEW_TASK))
        assertEquals(LaunchTarget.Meta, at(LaunchTarget.ACTION_META, flags = Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    @Test fun strangersAreNull() {
        assertNull(at(null))
        assertNull(at("android.intent.action.MAIN"))
        assertNull(at("app.pokihelp.action.SEARCH"))
        assertNull(at("app.pokihelp.action.open_update"))
    }

    @Test fun badTeamIdsAreRejected() {
        assertNull(at(LaunchTarget.ACTION_TEAM))
        assertNull(at(LaunchTarget.ACTION_TEAM, ""))
        assertNull(at(LaunchTarget.ACTION_TEAM, "   "))
        assertNull(at(LaunchTarget.ACTION_TEAM, "a".repeat(LaunchTarget.MAX_ID + 1)))
        assertNull(at(LaunchTarget.ACTION_TEAM, "../etc"))
        assertNull(at(LaunchTarget.ACTION_TEAM, "a b"))
        assertNull(at(LaunchTarget.ACTION_TEAM, "t\n1"))
        assertEquals(LaunchTarget.Team("a".repeat(LaunchTarget.MAX_ID), null), at(LaunchTarget.ACTION_TEAM, "a".repeat(LaunchTarget.MAX_ID)))
    }

    @Test fun aBadThreatIdIsDroppedNotTheTeam() {
        assertEquals(LaunchTarget.Team("t-1", null), at(LaunchTarget.ACTION_TEAM, "t-1", ""))
        assertEquals(LaunchTarget.Team("t-1", null), at(LaunchTarget.ACTION_TEAM, "t-1", "x/y"))
        assertEquals(LaunchTarget.Team("t-1", null), at(LaunchTarget.ACTION_TEAM, "t-1", "x".repeat(LaunchTarget.MAX_ID + 1)))
    }

    @Test fun extrasOnOtherActionsAreIgnored() {
        assertEquals(LaunchTarget.Meta, at(LaunchTarget.ACTION_META, "t-1", "x"))
    }

    @Test fun tapsKeepTheirOwnRequestCodes() {
        val codes = listOf(null, LaunchTarget.UpdateDialog(), LaunchTarget.Regulation, LaunchTarget.Meta, LaunchTarget.Team("a", null), LaunchTarget.Team("b", null)).map(::requestCodeOf)
        assertEquals(codes.size, codes.toSet().size)
        assertEquals(requestCodeOf(LaunchTarget.Team("a", null)), requestCodeOf(LaunchTarget.Team("a", "x"))) // same team: one pending intent, updated
    }

    @Test fun channelsAndIdsAreFixed() {
        assertEquals(listOf(7101, 7102, 7103, 7104, 7107), NotifyKind.entries.map { it.notificationId })
        assertEquals(listOf("app_update", "regulation", "watchlist", "team_alerts", "gift_codes"), NotifyKind.entries.map { it.channelId })
        assertNotEquals(NotifyKind.UPDATE.channelId, NotifyKind.TEAMS.channelId)
    }
    @Test fun widgetPokemonTapsRouteAndBadSpeciesAreRejected() {
        fun sp(id: String?, flags: Int = 0) = LaunchTarget.fromLaunch(LaunchTarget.ACTION_POKEMON, flags, null, null, id)
        assertEquals(LaunchTarget.Pokemon("kingambit"), sp("kingambit"))
        assertEquals(LaunchTarget.Pokemon("ogerpon-wellspring"), sp("ogerpon-wellspring"))
        assertEquals(LaunchTarget.Pokemon("a"), at(LaunchTarget.actionOf(LaunchTarget.Pokemon("a")), speciesOf = "a"))
        assertNull(sp(null))
        assertNull(sp(""))
        assertNull(sp("../x"))
        assertNull(sp("Kingambit"))
        assertNull(sp("a".repeat(LaunchTarget.MAX_ID + 1)))
        assertNull(sp("kingambit", Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY))
    }

    // Item 17b: the widget's date line opens Data status, on its own action and request code.
    @Test fun theNewCodeAlertOpensTheCodes() = assertEquals(LaunchTarget.Codes, at(LaunchTarget.actionOf(LaunchTarget.Codes)))

    @Test fun widgetDateLineOpensDataStatus() {
        assertEquals(LaunchTarget.DataStatus, at(LaunchTarget.ACTION_DATA_STATUS))
        assertEquals(LaunchTarget.DataStatus, at(LaunchTarget.actionOf(LaunchTarget.DataStatus)))
        assertEquals(LaunchTarget.ACTION_DATA_STATUS, app.pokihelp.widget.WidgetLinks.ACTION_DATA_STATUS)
        assertNull(at(LaunchTarget.ACTION_DATA_STATUS, flags = Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY))
        val codes = listOf(null, LaunchTarget.UpdateDialog(), LaunchTarget.Regulation, LaunchTarget.Meta, LaunchTarget.Pokemon("a"), LaunchTarget.DataStatus, LaunchTarget.Codes).map(::requestCodeOf)
        assertEquals(codes.size, codes.toSet().size)
    }
}
