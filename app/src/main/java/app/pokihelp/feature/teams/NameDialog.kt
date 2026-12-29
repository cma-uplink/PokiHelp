package app.pokihelp.feature.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.pokiType

/**
 * The pop-up for one name (a team, a folder, a version): it opens with the keyboard and all of [initial] selected. [emptyError]:
 * what an empty name says when it can't be saved; null lets it through as "" (a version loses its name).
 */
@Composable
internal fun NameDialog(
    title: String, label: String, confirm: String, onSave: (String) -> Unit, onDismiss: () -> Unit,
    initial: String = "", emptyError: String? = "Enter a name", maxChars: Int = Int.MAX_VALUE,
) = PixelDialog(onDismiss, Modifier.semantics { paneTitle = title }) {
    var name by rememberSaveable { mutableStateOf(initial) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val empty = name.isBlank() && emptyError != null
    val save = { if (empty) tried = true else onSave(name.trim()) }
    Column {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        PixelTextField(
            name, { name = it.take(maxChars) }, label, modifier = Modifier.padding(top = Spacing.md), error = emptyError?.takeIf { tried && empty },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { save() }),
            startSelected = true,
        )
        Row(Modifier.fillMaxWidth().padding(top = Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton("Cancel", onDismiss, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
            PixelButton(confirm, save, Modifier.weight(1f))
        }
    }
}

/** A team's name; an empty one is not saved. */
@Composable
internal fun RenameDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) =
    NameDialog("Rename team", "Team name", "Rename", onSave, onDismiss, current)

/** A folder's name: "Rename folder", or "New folder" when there is none yet. */
@Composable
internal fun FolderNameDialog(current: String?, onSave: (String) -> Unit, onDismiss: () -> Unit) =
    if (current == null) NameDialog("New folder", "Folder name", "Create", onSave, onDismiss, maxChars = FOLDER_NAME_MAX_CHARS)
    else NameDialog("Rename folder", "Folder name", "Rename", onSave, onDismiss, current, maxChars = FOLDER_NAME_MAX_CHARS)
