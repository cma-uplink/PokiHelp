package app.pokihelp

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.parseGameData
import java.io.File

/** The real generated data, read from the app assets (Gradle runs unit tests from the module dir). */
object RealData {
    val text: String by lazy { File("src/main/assets/champions.json").readText() }
    val data: GameData by lazy { parseGameData(text) }
}
