package app.pokihelp.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainCoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlin.coroutines.ContinuationInterceptor

/**
 * [edit] that finishes once started, so leaving the screen that asked for it never drops a save of the user's data.
 * Called from the main thread it moves off it: DataStore runs [change] in the caller's context, and [change] decodes and
 * encodes a whole list.
 */
internal suspend fun DataStore<Preferences>.editFully(change: suspend (MutablePreferences) -> Unit) {
    val onMain = currentCoroutineContext()[ContinuationInterceptor] is MainCoroutineDispatcher
    withContext(if (onMain) NonCancellable + Dispatchers.Default else NonCancellable) { edit(change) }
}
