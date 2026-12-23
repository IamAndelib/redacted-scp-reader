package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.RecordingRed
import app.redacted.reader.model.Block
import app.redacted.reader.original.LiveScreen
import app.redacted.reader.original.LiveStage
import app.redacted.reader.original.rememberLiveProgram

/** A program of the author's: a monitor on standby, and after a touch on it the program itself in its place. */
@Composable
internal fun LiveCard(live: Block.Live, actions: BlockActions, modifier: Modifier = Modifier) {
    var active by rememberSaveable { mutableStateOf(false) }
    var lost by rememberSaveable { mutableStateOf(false) }
    Column(modifier.card()) {
        when {
            lost -> CannotShow({ lost = false }, onOriginal = { actions.onOpenOriginal(live.frame) })
            active -> Active(live.frame, actions, onLost = { lost = true }, onDeactivate = { active = false })
            else -> Dormant { active = true }
        }
    }
}

@Composable
private fun Dormant(onActivate: () -> Unit) {
    StandbyScreen(onActivate)
    MediaBar {
        MediaWords(
            stringResource(R.string.live),
            stringResource(R.string.live_why),
            Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun Active(frame: String, actions: BlockActions, onLost: () -> Unit, onDeactivate: () -> Unit) {
    val program = rememberLiveProgram(frame, actions.onLink, onLost)
    var full by rememberSaveable { mutableStateOf(false) }
    val fill = { whole: Boolean ->
        program.leave()
        full = whole
    }
    Waking { LiveStage(program, away = full) }
    MediaBar {
        Box(Modifier.padding(start = 10.dp, end = 8.dp).size(8.dp).background(RecordingRed, CircleShape))
        Text(stringResource(R.string.live_now), Modifier.weight(1f), style = CardTitle)
        TextAction(stringResource(R.string.deactivate), {
            program.leave()
            onDeactivate()
        })
        IconButton({ fill(true) }) { Glyph(Glyphs.EXPAND, stringResource(R.string.fill_screen), size = 18.dp) }
    }
    if (full) LiveScreen(program, LocalExhibits.current?.file.orEmpty()) { fill(false) }
}
