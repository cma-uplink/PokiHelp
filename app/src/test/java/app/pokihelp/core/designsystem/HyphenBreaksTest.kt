package app.pokihelp.core.designsystem

import app.pokihelp.core.designsystem.components.breakAfterHyphen
import org.junit.Assert.assertEquals
import org.junit.Test

class HyphenBreaksTest {
    @Test fun noHyphenUnchanged() = assertEquals("Charizard", breakAfterHyphen("Charizard"))
    @Test fun joinerBeforeBreakAfter() = assertEquals("Charizard\u2060-\u200BMega\u2060-\u2060X", breakAfterHyphen("Charizard-Mega-X"))
    @Test fun shortFinalSegmentStaysGlued() = assertEquals("Garchomp\u2060-\u200BMega\u2060-\u2060Z", breakAfterHyphen("Garchomp-Mega-Z"))
    @Test fun threeCharTailMayBreak() = assertEquals("Urshifu\u2060-\u200BRapid\u2060-\u200BOne", breakAfterHyphen("Urshifu-Rapid-One"))
}
