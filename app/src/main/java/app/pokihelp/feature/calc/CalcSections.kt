package app.pokihelp.feature.calc

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What stands open on the Damage tab, by name. One and two panes put a section in different places of the page, where its own saved
 * state would be lost when the phone turns, so the tab holds them all.
 */
@Stable
internal class CalcSections(val values: SnapshotStateMap<String, Int> = mutableStateMapOf()) {
    companion object {
        val Saver = Saver<CalcSections, HashMap<String, Int>>(
            save = { HashMap(it.values) }, restore = { saved -> CalcSections(mutableStateMapOf<String, Int>().apply { putAll(saved) }) },
        )
    }
}

@Composable
internal fun rememberCalcSections(): CalcSections = rememberSaveable(saver = CalcSections.Saver) { CalcSections() }

/** The Damage tab's sections; null where a part is used on another page, which keeps its own. */
internal val LocalCalcSections = staticCompositionLocalOf<CalcSections?> { null }

/** Whether the section [name] is open, or a switch in it is on: [initial] until it is changed. */
@Composable
internal fun rememberSection(name: String, initial: Boolean): MutableState<Boolean> {
    val all = LocalCalcSections.current ?: return rememberSaveable { mutableStateOf(initial) }
    return remember(all, name) { Kept({ all.values[name]?.let { it != 0 } ?: initial }) { all.values[name] = if (it) 1 else 0 } }
}

/** The choice made in the section [name], by its place. */
@Composable
internal fun rememberSectionChoice(name: String, initial: Int): MutableState<Int> {
    val all = LocalCalcSections.current ?: return rememberSaveable { mutableIntStateOf(initial) }
    return remember(all, name) { Kept({ all.values[name] ?: initial }) { all.values[name] = it } }
}

private class Kept<T>(private val get: () -> T, private val set: (T) -> Unit) : MutableState<T> {
    override var value: T
        get() = get.invoke()
        set(v) = set.invoke(v)
    override fun component1(): T = value
    override fun component2(): (T) -> Unit = { value = it }
}
