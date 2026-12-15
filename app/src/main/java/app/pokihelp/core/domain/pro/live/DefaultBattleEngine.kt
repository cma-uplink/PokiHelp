package app.pokihelp.core.domain.pro.live

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.pro.BattleEngine
import app.pokihelp.core.domain.pro.BattleView
import app.pokihelp.core.domain.pro.LiveMatchup
import app.pokihelp.core.domain.pro.SetInference
import app.pokihelp.core.domain.pro.TurnIdea
import app.pokihelp.core.domain.pro.advisor.TurnAdvisor
import app.pokihelp.core.domain.pro.infer.DefaultSetInference

/** The real battle engine (spec 5.7, 6.1-6.4): set inference, live matchups and turn ideas. Pure, deterministic, thread-safe. */
class DefaultBattleEngine(private val data: GameData, usage: UsageFormat?) : BattleEngine {
    override val inference: SetInference = DefaultSetInference(data, usage)

    override fun matchups(view: BattleView): List<LiveMatchup> = liveMatchups(BattleContext(data, view))

    override fun turnIdeas(view: BattleView, limit: Int, checkCancel: () -> Unit): List<TurnIdea> =
        TurnAdvisor(BattleContext(data, view), checkCancel).ideas(limit)
}
