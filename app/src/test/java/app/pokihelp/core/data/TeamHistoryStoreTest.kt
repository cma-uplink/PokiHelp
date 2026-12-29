package app.pokihelp.core.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TeamHistoryStoreTest {
    private var ids = 0
    private fun TestScope.history(
        ds: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> = MemoryPrefsStore(),
        teams: TeamsState = TeamsState(listOf(Team("t", "x"))),
    ) = TeamHistoryStore(ds, flowOf(teams), backgroundScope, clock = { testScheduler.currentTime }, newId = { "v${ids++}" })

    /** Runs the debounce and the background writes (advanceUntilIdle ignores backgroundScope). */
    private fun TestScope.settle() { advanceTimeBy(HISTORY_DEBOUNCE_MS + 1); runCurrent() }

    private fun t(name: String, folder: String? = null) = Team("t", name, folder = folder)

    private suspend fun TeamHistoryStore.list() = versions("t").first().versions

    @Test fun threeEditsWithinFourSecondsMakeOneVersion() = runTest {
        val h = history()
        h.onEdited(t("a")); advanceTimeBy(1_000)
        h.onEdited(t("b")); advanceTimeBy(1_000)
        h.onEdited(t("c")); advanceTimeBy(3_999); runCurrent()
        assertEquals(emptyList<TeamVersion>(), h.list())
        advanceTimeBy(2); runCurrent()
        assertEquals(listOf("c"), h.list().map { it.team.name })
        assertEquals("edit", h.list().single().kind)
    }

    @Test fun identicalTeamIsNotAppended() = runTest {
        val h = history()
        h.onEdited(t("a")); settle()
        h.onEdited(t("a", folder = "Rain")); settle() // only the folder differs: not an edit
        assertEquals(1, h.list().size)
        h.onEdited(t("b")); settle()
        assertEquals(listOf("a", "b"), h.list().map { it.team.name })
    }

    @Test fun openedIsRecordedOnlyWhenEmpty() = runTest {
        val h = history()
        h.onOpened(t("a")); settle()
        h.onOpened(t("b")); settle()
        assertEquals(listOf("a" to "opened"), h.list().map { it.team.name to it.kind })
    }

    @Test fun capKeepsNewestFortyUnnamedAndEveryNamed() = runTest {
        val h = history()
        h.onEdited(t("first")); settle()
        assertEquals(NameResult.SAVED, h.rename("t", "v0", "  Before the swap  "))
        repeat(50) { h.onEdited(t("e$it")); settle() }
        val list = h.list()
        assertEquals(41, list.size)
        assertEquals("Before the swap", list.first().label)
        assertEquals("e10", list[1].team.name)
        assertEquals("e49", list.last().team.name)
    }

    @Test fun twentyFirstNameIsRefusedAndBlankUnnames() = runTest {
        val h = history()
        repeat(21) { h.onEdited(t("e$it")); settle() }
        repeat(20) { assertEquals(NameResult.SAVED, h.rename("t", "v$it", "n$it")) }
        assertEquals(NameResult.FULL, h.rename("t", "v20", "one more"))
        assertEquals(NameResult.SAVED, h.rename("t", "v19", "renamed")) // renaming a named one is fine
        assertEquals(NameResult.SAVED, h.rename("t", "v0", " "))
        assertNull(h.list().first { it.id == "v0" }.label)
        assertEquals(NameResult.SAVED, h.rename("t", "v20", "x".repeat(40)))
        assertEquals(VERSION_LABEL_MAX, h.list().first { it.id == "v20" }.label!!.length)
    }

    @Test fun restoreSavesBeforeRestoreThenRestore() = runTest {
        val h = history()
        h.onEdited(t("old")); settle()
        val old = h.list().single()
        h.onEdited(t("pending")) // still waiting when the restore happens
        val now = t("now", folder = "Rain")
        val restored = h.restore(now, old)
        assertEquals(Team("t", "old", folder = "Rain"), restored)
        settle() // the cancelled pending edit must not land after the restore
        assertEquals(listOf("old" to "edit", "now" to "before-restore", "old" to "restore"), h.list().map { it.team.name to it.kind })
        h.onEdited(restored!!); settle() // the editor applies it: same as the newest, so no extra version
        assertEquals(3, h.list().size)
    }

    @Test fun restoreSkipsBeforeRestoreWhenCurrentIsSaved() = runTest {
        val h = history()
        h.onEdited(t("a")); settle()
        h.onEdited(t("b")); settle()
        h.restore(t("b"), h.list().first())
        assertEquals(listOf("edit", "edit", "restore"), h.list().map { it.kind })
    }

    @Test fun restoreFailsSafelyWhenHistoryCantBeWritten() = runTest {
        val flaky = FlakyStore()
        val h = history(flaky)
        h.onEdited(t("a")); settle()
        flaky.failWrites.set(1)
        assertNull(h.restore(t("b"), h.list().single()))
        assertEquals(1, h.list().size)
    }

    @Test fun badEntryIsSkippedAndDroppedOnNextWrite() = runTest {
        val ds = MemoryPrefsStore()
        ds.edit { it[stringPreferencesKey("h_t")] = """[{"id":"x","at":1,"team":{"id":"t","name":"ok"}},{"id":"y","at":2,"team":{"nature":"SPICY"}}]""" }
        val h = history(ds)
        assertEquals(listOf("ok"), h.list().map { it.team.name })
        h.onEdited(t("next")); settle()
        assertEquals(listOf("ok", "next"), h.list().map { it.team.name })
        assertFalse("SPICY" in ds.data.first()[stringPreferencesKey("h_t")]!!)
    }

    @Test fun unreadableListIsAnErrorThenKeptAsideNotOverwritten() = runTest {
        val ds = MemoryPrefsStore()
        ds.edit { it[stringPreferencesKey("h_t")] = "{not json" }
        val h = history(ds)
        assertTrue(h.versions("t").first().error)
        h.onEdited(t("a")); settle()
        assertEquals(listOf("a"), h.list().map { it.team.name })
        assertEquals("{not json", ds.data.first()[stringPreferencesKey("bad_h_t")])
    }

    @Test fun readAndWriteFailuresNeverThrow() = runTest {
        assertTrue(history(FlakyStore(failReads = true)).versions("t").first().error)
        val flaky = FlakyStore(failWrites = 5)
        val h = history(flaky)
        h.onOpened(t("a")); h.onEdited(t("b")); settle()
        assertEquals(NameResult.FAILED, h.rename("t", "v0", "x"))
        assertEquals(emptyList<TeamVersion>(), h.list())
    }

    @Test fun orphansArePrunedOnStart() = runTest {
        val ds = MemoryPrefsStore()
        ds.edit {
            it[stringPreferencesKey("h_t")] = "[]"
            it[stringPreferencesKey("h_gone")] = "[]"
            it[stringPreferencesKey("bad_h_gone")] = "x"
        }
        history(ds); settle()
        assertEquals(setOf("h_t"), ds.data.first().asMap().keys.map { it.name }.toSet())
    }

    @Test fun noPruneWhenTeamsCantAllBeRead() = runTest {
        val ds = MemoryPrefsStore()
        ds.edit { it[stringPreferencesKey("h_gone")] = "[]" }
        history(ds, TeamsState(emptyList(), error = true)); settle()
        history(ds, TeamsState(listOf(Team("t", "x")), unreadable = 1)); settle()
        assertNotNull(ds.data.first()[stringPreferencesKey("h_gone")])
    }

    /** Only the copy-and-reset half: the replacement write's file rename can't replace a file on a Windows JVM. */
    @Test fun aDamagedFileStartsEmptyOnceACopyIsKept() = runBlocking {
        val file = app.pokihelp.tempPrefsFile().apply { writeText("bad proto") }
        val aside = java.io.File(file.path + ".aside")
        val handler = emptyAfterCopy(StoreFile(file, aside) { 5L })
        assertEquals(emptyPreferences(), handler.handleCorruption(CorruptionException("bad proto")))
        assertEquals("bad proto", java.io.File(aside, "${file.name}-5.copy").readText())
        file.delete()
        assertTrue("without a copy nothing is replaced", runCatching { handler.handleCorruption(CorruptionException("bad proto")) }.exceptionOrNull() is java.io.IOException)
    }

    @Test fun unreadableFileMeansNoRestoreSoNothingChanges() = runTest {
        val h = history(FlakyStore(failReads = true, failWrites = Int.MAX_VALUE))
        assertNull(h.restore(t("b"), TeamVersion("v", 0, t("a"))))
    }

    @Test fun editedAtIsTheNewestVersionsTime() = runTest {
        val ds = MemoryPrefsStore()
        val h = history(ds)
        assertEquals(emptyMap<String, Long>(), h.editedAt.first())
        h.onEdited(t("a")); settle()
        val first = h.editedAt.first().getValue("t")
        h.onEdited(t("b")); settle()
        assertEquals(h.list().last().at, h.editedAt.first().getValue("t"))
        assertTrue(h.editedAt.first().getValue("t") > first)
        ds.edit { it[stringPreferencesKey("h_broken")] = "nope" } // one unreadable team never hides the others
        assertEquals(setOf("t"), h.editedAt.first().keys)
        assertEquals(emptyMap<String, Long>(), history(app.pokihelp.FlakyStore(failReads = true)).editedAt.first())
    }

    @Test fun versionsKeepShinyAndKeep() = runTest {
        val h = history()
        val team = Team("t", "x", listOf(TeamSlot("garchomp", shiny = true, keep = setOf(3))))
        h.onEdited(team); settle()
        assertEquals(team, h.list().last().team)
    }
}
