package app.pokihelp.core.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The debug-only update test hook: release builds have none, and cleartext is allowed to 127.0.0.1 in debug only. */
class UpdateTestHookTest {
    private val gradle = File("build.gradle.kts").readText().replace("\r\n", "\n")

    private fun block(name: String): String {
        val start = Regex("""\n\s+$name \{""").find(gradle)!!.range.last
        var depth = 1
        var i = start + 1
        while (depth > 0) { if (gradle[i] == '{') depth++ else if (gradle[i] == '}') depth--; i++ }
        return gradle.substring(start, i)
    }

    @Test fun releaseBuildsHaveNoTestHook() {
        val release = block("release")
        assertTrue(release.contains("""buildConfigField("String", "UPDATE_TEST_BASE", "\"\"")"""))
        assertTrue("release never reads the property", !release.contains("updateTestBase"))
        assertEquals("the property is read in one place", 1, Regex("""gradleProperty\("updateTestBase"\)""").findAll(gradle).count())
        assertTrue(block("debug").contains("UPDATE_TEST_BASE\", \"\\\"\$updateTestBase"))
    }

    @Test fun cleartextOnlyInDebugAndOnlyToLoopback() {
        assertTrue(!File("src/main/AndroidManifest.xml").readText().contains("networkSecurityConfig"))
        assertTrue(!File("src/main/AndroidManifest.xml").readText().contains("usesCleartextTraffic"))
        val config = File("src/debug/res/xml/network_security_config.xml").readText()
        assertEquals(listOf("127.0.0.1"), Regex("<domain[^>]*>([^<]+)</domain>").findAll(config).map { it.groupValues[1] }.toList())
        assertTrue(!config.contains("base-config"))
        assertTrue(!File("src/main/res/xml").listFiles().orEmpty().any { it.name.startsWith("network_security") })
    }
}
