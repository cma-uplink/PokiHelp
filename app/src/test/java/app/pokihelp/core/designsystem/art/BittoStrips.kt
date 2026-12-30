package app.pokihelp.core.designsystem.art

import java.io.File
import javax.imageio.ImageIO

/** The mascot's strips as the app ships them, read without a device. */
internal object BittoStrips {
    val dir = File("src/main/assets")

    /** ARGB pixels of [pose]'s loop [frame], row by row; clear pixels are 0. */
    fun pixels(pose: BittoPose, frame: Int = 0, grid: Int = Bitto.GRID, dark: Boolean = false): IntArray {
        val img = ImageIO.read(File(dir, Bitto.asset(pose, grid)))
        val px = IntArray(grid * grid) { i -> img.getRGB(frame.mod(pose.frames) * grid + i % grid, i / grid).let { if (it ushr 24 == 0) 0 else it } }
        return Bitto.outlined(px, dark)
    }
}
