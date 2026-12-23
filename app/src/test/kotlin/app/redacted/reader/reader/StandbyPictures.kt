package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test

class StandbyPictures : Screenshots() {
    private fun standby(name: String, dark: Boolean = true, fontScale: Float = 1f) = screenshot(name, dark = dark, fontScale = fontScale) {
        Column(Modifier.fillMaxWidth().padding(PageMargin), Arrangement.spacedBy(16.dp)) {
            BlockView(text("The camera was left running."), actions())
            Column(Modifier.card()) { StandbyScreen({}) }
            BlockView(text("Nobody has asked for the tape."), actions())
        }
    }

    @Test
    fun standby() {
        standby("standby-dark")
        standby("standby-light", dark = false)
        standby("standby-200", fontScale = 2f)
    }
}
