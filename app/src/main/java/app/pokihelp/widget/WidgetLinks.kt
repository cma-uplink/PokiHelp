package app.pokihelp.widget

import android.content.Context
import android.content.Intent
import app.pokihelp.MainActivity

/** Intents the widget sends to MainActivity: explicit, with our own actions; routing them is MainActivity's job. */
object WidgetLinks {
    const val ACTION_META = "app.pokihelp.action.META"
    const val ACTION_POKEMON = "app.pokihelp.action.POKEMON"
    const val EXTRA_SPECIES = "species"
    private val SAFE = Regex("[a-z0-9-]+")

    /** The species id when it is plain `a-z0-9-`, else null. */
    fun parseSpecies(id: String?): String? = id?.takeIf { SAFE.matches(it) }

    fun meta(context: Context): Intent = Intent(context, MainActivity::class.java).setAction(ACTION_META)

    fun pokemon(context: Context, id: String): Intent =
        Intent(context, MainActivity::class.java).setAction(ACTION_POKEMON).putExtra(EXTRA_SPECIES, parseSpecies(id) ?: "")
}
