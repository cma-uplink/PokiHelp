package app.pokihelp.core.domain.brain

/** The one place that picks the brain: SP2 changes the body to `DefaultTeamBrain(ctx)`. */
object BrainFactory { fun create(ctx: BrainContext, duels: DuelCache = DuelCache(), pairs: PairCache = PairCache()): TeamBrain = DefaultTeamBrain(ctx, duels, pairs) }
