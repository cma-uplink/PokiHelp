package app.pokihelp.widget

import androidx.core.net.toUri
import android.content.Context
import android.content.Intent
import app.pokihelp.MainActivity
import app.pokihelp.ui.LaunchTarget

/** Intents the widget sends to MainActivity: explicit, with our own actions; routing them is MainActivity's job. */
object WidgetLinks {
    // The same actions and extras as notification taps: MainActivity turns them into a LaunchTarget on cold and warm starts.
    const val ACTION_META = LaunchTarget.ACTION_META
    const val ACTION_POKEMON = LaunchTarget.ACTION_POKEMON
    const val ACTION_DATA_STATUS = LaunchTarget.ACTION_DATA_STATUS
    const val EXTRA_SPECIES = LaunchTarget.EXTRA_SPECIES
    private val SAFE = Regex("[a-z0-9-]+")

    /** The species id when it is plain `a-z0-9-`, else null. */
    fun parseSpecies(id: String?): String? = id?.takeIf { SAFE.matches(it) }

    // The data URI keeps each PendingIntent apart: intents that differ only in extras would otherwise be one.
    fun meta(context: Context): Intent = Intent(context, MainActivity::class.java).setAction(ACTION_META).setData("wardeko://widget/meta".toUri())

    /** The "updated … · N days old" line: the data status page, where the user sees why and can try again. */
    fun dataStatus(context: Context): Intent =
        Intent(context, MainActivity::class.java).setAction(ACTION_DATA_STATUS).setData("wardeko://widget/data-status".toUri())

    fun pokemon(context: Context, id: String): Intent =
        Intent(context, MainActivity::class.java).setAction(ACTION_POKEMON).putExtra(EXTRA_SPECIES, parseSpecies(id) ?: "")
            .setData("wardeko://widget/pokemon/${parseSpecies(id) ?: "unknown"}".toUri())
}
