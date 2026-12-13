package app.pokihelp.core.designsystem

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class IconsTest {
    @Test fun pathDataMatchesViewport() {
        val files = File("src/main/res/drawable").listFiles { f -> f.name.startsWith("ic_") && f.extension == "xml" }!!
        assertTrue("no icons found", files.isNotEmpty())
        for (f in files) {
            val xml = f.readText()
            val vp = Regex("""viewportWidth="([\d.]+)"""").find(xml)!!.groupValues[1].toDouble()
            val maxNum = Regex("""pathData="([^"]+)"""").findAll(xml).flatMap { m ->
                Regex("""-?\d*\.?\d+""").findAll(m.groupValues[1]).map { Math.abs(it.value.toDouble()) }
            }.max()
            if (vp == 960.0) assertTrue("${f.name}: max $maxNum too small for 960 viewport", maxNum > 100)
            else assertTrue("${f.name}: max $maxNum too big for $vp viewport", maxNum <= vp)
        }
    }

    @Test fun calcIconsExist() {
        for (n in listOf("warning", "schedule", "shield", "swap_vert", "expand_more", "expand_less", "remove", "auto_awesome"))
            assertTrue("missing ic_$n.xml", File("src/main/res/drawable/ic_$n.xml").exists())
    }

    @Test fun detailIconsExist() {
        for (n in listOf("star", "star_fill1", "compare_arrows", "visibility_off", "flare", "radio_button_checked", "contrast"))
            assertTrue("missing ic_$n.xml", File("src/main/res/drawable/ic_$n.xml").exists())
    }
}
