package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import org.junit.Test

/** Every pose of the mascot and every frame of its loop, at 2x on the mdpi test screen: one pose per row. */
class MascotScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun mascotSheet() = snap("mascot_sheet") {
        Column(Modifier.padding(4.dp)) {
            for (pose in BittoPose.entries) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(pose.name, Modifier.width(84.dp), style = MaterialTheme.typography.labelSmall)
                for (f in 0 until pose.frames) BittoImage(pose, 64.dp, frame = f)
            }
        }
    }
}
