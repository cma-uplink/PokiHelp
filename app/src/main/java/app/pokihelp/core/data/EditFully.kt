package app.pokihelp.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** [edit] that finishes once started, so leaving the screen that asked for it never drops a save of the user's data. */
internal suspend fun DataStore<Preferences>.editFully(change: suspend (MutablePreferences) -> Unit) {
    withContext(NonCancellable) { edit(change) }
}
