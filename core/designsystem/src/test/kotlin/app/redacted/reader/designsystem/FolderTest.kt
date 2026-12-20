package app.redacted.reader.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test

class FolderTest : Screenshots() {
    @Test
    fun small() = screenshot("folders-small") {
        FlowRow(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp), Arrangement.spacedBy(16.dp)) {
            Folder("131", null)
            ObjectClass.entries.forEach { Folder("173", it) }
            listOf("3000-J", null, "8900-EX").forEach { Folder(it, ObjectClass.KETER) }
        }
    }

    @Test
    fun front() = listOf(1f, 2f).forEach { scale ->
        screenshot("folder-front-$scale", fontScale = scale) {
            Column(Modifier.padding(16.dp).width(320.dp), Arrangement.spacedBy(16.dp)) {
                FolderFront("173", "Euclid", ObjectClass.EUCLID) { FolderButton({}) { Text("Read") } }
                FolderFront("Sixty characters are as long as the name of a file ever gets", "Thaumiel", ObjectClass.THAUMIEL) {}
            }
        }
    }
}
