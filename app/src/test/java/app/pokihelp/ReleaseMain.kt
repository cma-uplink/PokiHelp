package app.pokihelp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.setMain

/**
 * Call after a test that used `Dispatchers.setMain`, instead of `resetMain()`. A view model's `WhileSubscribed` stop timer
 * can fire seconds later; with no Main dispatcher it throws, and kotlinx-coroutines-test then fails an unrelated test.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun releaseMain() = Dispatchers.setMain(Dispatchers.Unconfined)
