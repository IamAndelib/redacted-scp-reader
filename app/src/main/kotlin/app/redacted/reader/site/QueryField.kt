package app.redacted.reader.site

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.model.slugFor

/** Opens a file by its number. The normal keyboard, because some numbers have letters, such as 1730-J. */
@Composable
fun QueryField(onOpen: (slug: String) -> Unit, modifier: Modifier = Modifier) {
    var typed by rememberSaveable { mutableStateOf("") }
    var wrong by rememberSaveable { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = typed,
        onValueChange = {
            typed = it
            wrong = false
        },
        modifier = modifier,
        label = { Text(stringResource(R.string.query)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        supportingText = if (!wrong) null else {
            { Text(stringResource(R.string.query_not_a_number), Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        },
        isError = wrong,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = {
            val slug = slugFor(typed)
            if (slug == null) {
                wrong = true
            } else {
                keyboard?.hide()
                onOpen(slug)
            }
        }),
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
    )
}
