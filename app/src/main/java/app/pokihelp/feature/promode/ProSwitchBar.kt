package app.pokihelp.feature.promode

import androidx.compose.runtime.Composable

/** Gates pro mode (P11): the Settings switch, dense tokens and the switch bar. PT10 sets it to true in its last commit. */
const val PRO_MODE_READY = false

/** P11, at the top of Calc, Stat tiers and the tracker; [current] is the route shown, [onGo] opens another tool. Stub: draws nothing. */
@Composable
fun ProSwitchBar(current: String, onGo: (String) -> Unit) {}
