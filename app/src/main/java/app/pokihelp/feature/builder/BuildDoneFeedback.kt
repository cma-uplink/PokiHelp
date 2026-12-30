package app.pokihelp.feature.builder

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback

/** Reports a search that found teams, on whatever page the user is by then. A stopped or empty one reports nothing. */
@Composable
internal fun BuildDoneFeedback(search: BuildSearch) {
    val fire by rememberUpdatedState(rememberFeedback())
    LaunchedEffect(search) {
        var working = false
        search.run.collect { r ->
            if (working && r != null && r.progress == null && r.finished?.teams?.isNotEmpty() == true) fire(Feedback.SearchDone)
            working = r?.progress != null
        }
    }
}
