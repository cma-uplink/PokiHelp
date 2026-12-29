package app.pokihelp.feature.teams.share

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import app.pokihelp.boards.TeamFixtures
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.components.StatusTone.GOOD
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.qr.QrCode
import app.pokihelp.installFakeSprites
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The team picture as it leaves the app: drawn by the real renderer with the phone's own faces. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class SharePictureTest {
    private val f = TeamFixtures
    private val app get() = RuntimeEnvironment.getApplication()
    @Before fun sprites() = installFakeSprites()

    private fun picture(dark: Boolean): Bitmap = runBlocking {
        renderTeamCard(app, f.team, f.data, dark, cardSubLine(BattleFormat.DOUBLES, f.data.regulation, null), CardGrade("A", GOOD, "82"))
    }

    /** Every module of the drawn code is read back from the picture; it is the team's code, black on white in both looks. */
    @Test fun theDrawnCodeIsTheTeamsCode() {
        val code = QrCode.encode(encodeTeamCode(f.team, f.data))
        for (dark in listOf(false, true)) {
            val bmp = picture(dark)
            assertEquals(1080 to 1350, bmp.width to bmp.height)
            val faces = CardFaces(app)
            val l = cardLayout(CardInput(f.team.name, cardMembers(f.team, f.data), cardSubLine(BattleFormat.DOUBLES, f.data.regulation, null), dark, code, CardGrade("A", GOOD, "82"))) { t, st -> faces.paint(st).measureText(t) }
            assertPageHolds(l) { t, st -> faces.paint(st).measureText(t) }
            val op = l.ops.filterIsInstance<CardOp.Qr>().single()
            assertTrue("at least 3 px a module", op.cell >= 3)
            val q = CardSpec.QR_QUIET
            for (y in -q until code.size + q) for (x in -q until code.size + q) {
                val black = x in 0 until code.size && y in 0 until code.size && code[x, y]
                assertEquals("$x,$y", if (black) Color.BLACK else Color.WHITE, bmp.getPixel(op.r.x + (x + q) * op.cell + op.cell / 2, op.r.y + (y + q) * op.cell + op.cell / 2))
            }
            // For a scan with a real reader, outside the test.
            File("build/art-preview").mkdirs()
            File("build/art-preview/team-picture-${if (dark) "dark" else "light"}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
