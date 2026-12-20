package app.redacted.reader.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.ReaderTheme
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test

class ScreenshotTest : Screenshots() {
    @Test
    fun badges() = listOf(true, false).forEach { dark ->
        screenshot("badges-${if (dark) "dark" else "light"}", dark = dark) {
            FlowRow { ObjectClass.entries.forEach { ObjectClassBadge(it, Modifier.padding(4.dp)) } }
        }
    }

    @Test
    fun fonts() = screenshot("fonts") {
        Column(Modifier.padding(16.dp)) {
            Text("173", fontFamily = TitleFont, fontSize = 72.sp)
            listOf("Book" to BookFont, "Facts" to FactFont, "Plain" to PlainFont).forEach { (name, font) ->
                Text("$name 0123 ÄЖΩ \u2588\u2588\u2588", fontFamily = font, fontSize = 18.sp)
                Text("$name bold", fontFamily = font, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Text("Book italic", fontFamily = BookFont, fontSize = 18.sp, fontStyle = FontStyle.Italic)
        }
    }

    @Test
    fun pages() = screenshot("pages") {
        Column {
            (listOf(null) + ReaderTheme.entries).forEach { theme ->
                PageTheme(theme) {
                    Surface(Modifier.width(320.dp)) {
                        Row(Modifier.padding(12.dp), Arrangement.spacedBy(12.dp)) {
                            Text(theme?.name ?: "As the app")
                            Text("quiet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("link", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
