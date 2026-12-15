package app.pokihelp.core.domain.pro

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.pro.live.DefaultBattleEngine

/** The real engine (PT2); `StubBattleEngine` stays for tests and previews. */
object BattleEngines { fun create(data: GameData, usage: UsageFormat?): BattleEngine = DefaultBattleEngine(data, usage) }
