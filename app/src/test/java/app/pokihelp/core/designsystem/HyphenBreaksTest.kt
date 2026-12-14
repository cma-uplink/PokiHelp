package app.pokihelp.core.designsystem

import app.pokihelp.core.designsystem.components.breakAfterHyphen
import org.junit.Assert.assertEquals
import org.junit.Test

class HyphenBreaksTest {
    @Test fun noHyphenUnchanged() = assertEquals("Charizard", breakAfterHyphen("Charizard"))
    @Test fun joinerBeforeBreakAfter() = assertEquals("Charizard\u2060-\u200BMega\u2060-\u200BX", breakAfterHyphen("Charizard-Mega-X"))
}
