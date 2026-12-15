package app.pokihelp.core.domain.pro

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.UsageFormat

/** PT2 changes the body to `DefaultBattleEngine(data, usage)`. */
object BattleEngines { fun create(data: GameData, usage: UsageFormat?): BattleEngine = StubBattleEngine(data, usage) }
