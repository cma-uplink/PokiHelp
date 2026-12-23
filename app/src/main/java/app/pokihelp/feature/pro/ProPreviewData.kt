package app.pokihelp.feature.pro

import app.pokihelp.core.data.meta.UsageFormat

/**
 * Preview data only: a Smogon usage file format for @Preview source lines. Previews build their text from it with
 * [usageSourceText] and [shortSource], as the app does, so no shipping screen holds a hard-coded month.
 */
internal val previewUsageFormat = UsageFormat("gen9championsvgc2026regmc", "Reg M-C", "2026-11", 1630, 1_063_949, listOf("2026-11"), pokemon = emptyList())
