package app.pokihelp

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.18.0 crashed on every launch: R8 removed WorkDatabase_Impl's constructor, which WorkManager needs by reflection. */
class ProguardRulesTest {
    @Test
    fun roomDatabaseConstructorsAreKept() {
        val rules = listOf(File("proguard-rules.pro"), File("app/proguard-rules.pro")).first { it.exists() }.readText()
        assertTrue(rules.contains("-keep class * extends androidx.room.RoomDatabase { <init>(); }"))
    }
}
