package app.pokihelp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.DataRepository
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.UpdateResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface DataState {
    data object Loading : DataState
    data class Ready(val data: GameData) : DataState
}

class AppViewModel(
    repo: DataRepository,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    /** The launch check; never forced, so the 6-hour throttle applies. */
    launchCheck: suspend (force: Boolean) -> UpdateResult = repo::checkForUpdate,
) : ViewModel() {
    private val _state = MutableStateFlow<DataState>(DataState.Loading)
    val state: StateFlow<DataState> = _state.asStateFlow()
    private val _messages = Channel<String>(Channel.BUFFERED)
    /** One-shot snackbar messages. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    init {
        viewModelScope.launch {
            _state.value = DataState.Ready(withContext(ioDispatcher) { repo.load() })
            if (launchCheck(false) == UpdateResult.UPDATED) {
                repo.data.value?.let { _state.value = DataState.Ready(it) }
                _messages.send("Data updated")
            }
        }
    }
}
