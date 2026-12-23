package app.redacted.reader.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Acs
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.RiskClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassBarTest : ScreenTest() {
    private val acs = Acs(ObjectClass.EUCLID, 2, null, DisruptionClass.VLAM, RiskClass.CAUTION)

    private fun read(article: Article) = screen.setContent {
        RedactedTheme { ReadingPage("SCP-173", ReaderState.Shown(article), ReaderSettings(), {}, {}, {}, {}, {}, {}) }
    }

    @Test
    fun `the page starts with the class, disruption and risk`() {
        read(Lamp.copy(acs = acs))
        // The words drawn on the panel are in the screen pictures; a screen reader hears them written out.
        screen.onNode(
            hasClickAction() and hasContentDescription("Class: Euclid. Disruption: Vlam, 2 of 5. Risk: Caution, 2 of 5. Threat assessment"),
        )
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `tapping them explains each, and the cross closes it`() {
        read(Lamp.copy(acs = acs))
        screen.onNode(hasContentDescription("Class:", substring = true)).performClick()
        screen.onNodeWithText("THREAT ASSESSMENT").assertIsDisplayed()
        listOf("Containment: uncertain. Constant watch.", "A breach would stay local.", "Harm to personnel: minor.")
            .forEach { screen.onNodeWithText(it).assertIsDisplayed() }
        listOf("Disruption: Vlam, 2 of 5", "Risk: Caution, 2 of 5").forEach {
            screen.onNode(hasContentDescription(it) and isHeading()).assertIsDisplayed()
        }
        screen.onNodeWithContentDescription("Close").performClick()
        screen.waitForIdle()
        screen.onNodeWithText("THREAT ASSESSMENT").assertDoesNotExist()
    }

    @Test
    fun `it is one piece, without the page showing between its parts`() {
        screen.setContent { RedactedTheme { Surface { Box(Modifier.width(360.dp)) { ClassBarView(acs) } } } }
        val bar = screen.onNode(hasContentDescription("Class:", substring = true)).captureToImage().asAndroidBitmap()
        val page = bar.getPixel(0, 0)
        val corner = with(screen.density) { 10.dp.roundToPx() }
        val seen = (corner until bar.height - corner).sumOf { y -> (0 until bar.width).count { x -> bar.getPixel(x, y) == page } }
        assertEquals("pixels of the page inside the bar", 0, seen)
    }

    @Test
    fun `an esoteric class shows the name its page gives it`() {
        read(
            Lamp.copy(
                classes = listOf(ClassLabel(ObjectClass.ESOTERIC, "Thaumiel")),
                acs = Acs(ObjectClass.ESOTERIC, 5, "Thaumiel", null, RiskClass.DANGER),
            ),
        )
        screen.onNode(hasContentDescription("Class: Thaumiel. Risk: Danger, 4 of 5. Threat assessment")).assertIsDisplayed()
    }

    @Test
    fun `an older header says its level and access, and the classes it struck out`() {
        read(Lamp.copy(acs = Acs(ObjectClass.SAFE, 2, access = "Classified", formerly = listOf("Euclid"))))
        val said = "Class: Safe. Formerly: Euclid. Clearance: Level 2. Access: Classified. Threat assessment"
        screen.onNode(hasContentDescription(said)).assertIsDisplayed()
    }

    @Test
    fun `a page without the bar has no class bar`() {
        read(Lamp)
        screen.onNode(hasContentDescription("Class:", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `bars in the text show where they are, each once`() {
        val later = Acs(ObjectClass.KETER, 5, null, DisruptionClass.AMIDA, RiskClass.CRITICAL)
        read(Lamp.copy(acs = acs, blocks = listOf(Block.ClassBar(acs), text("It changed.")) + Lamp.blocks + Block.ClassBar(later)))
        screen.onAllNodes(hasContentDescription("Class: Euclid", substring = true)).assertCountEquals(1)
        screen.onNodeWithTag("article").performScrollToIndex(Lamp.blocks.size + 2)
        screen.onNode(
            hasContentDescription("Class: Keter. Disruption: Amida, 5 of 5. Risk: Critical, 5 of 5. Threat assessment"),
        ).assertIsDisplayed().performClick()
        screen.onNode(hasContentDescription("Risk: Critical, 5 of 5")).assertIsDisplayed()
    }

    @Test
    fun `a disruption or risk outside the system shows its word, without a level`() {
        read(Lamp.copy(acs = Acs(ObjectClass.KETER, 3, disruptionName = "Glimmer", riskName = "Murky")))
        screen.onNode(
            hasContentDescription("Class: Keter. Disruption: Glimmer. Risk: Murky. Threat assessment"),
        ).assertIsDisplayed().performClick()
        screen.onNodeWithText("Disruption: Glimmer").assertIsDisplayed()
        screen.onNodeWithText("Risk: Murky").assertIsDisplayed()
        screen.onAllNodesWithText("The page’s own scale.").assertCountEquals(2)
    }

    @Test
    fun `a bar the page keeps in a fold stays in the fold`() {
        read(Lamp.copy(acs = acs, blocks = Lamp.blocks + Block.Collapsible("+ Open", "- Close", listOf(Block.ClassBar(acs)))))
        screen.onNode(hasContentDescription("Class:", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `the card's cross sits at its edge, however short its lines`() {
        screen.setContent { RedactedTheme { Box(Modifier.width(400.dp)) { ThreatContent(acs) {} } } }
        val cross = screen.onNodeWithContentDescription("Close").fetchSemanticsNode().boundsInRoot
        assertTrue("$cross", with(screen.density) { 400.dp.toPx() } - cross.right < with(screen.density) { 24.dp.toPx() })
    }

    @Test
    fun `each ladder names its five steps, and a tap on one says what it means`() {
        screen.setContent { RedactedTheme { ThreatContent(acs) {} } }
        listOf(
            listOf("Dark", "Vlam", "Keneq", "Ekhi", "Amida"),
            listOf("Notice", "Caution", "Warning", "Danger", "Critical"),
        ).forEach { ladder ->
            ladder.forEachIndexed { i, step ->
                screen.onNode(hasContentDescription("$step, ${i + 1} of 5")).assertHeightIsAtLeast(48.dp).assertHasClickAction()
            }
        }
        screen.onNode(hasContentDescription("Amida, 5 of 5")).performClick()
        screen.onNodeWithText("Amida: A breach would reach the whole world.").assertIsDisplayed()
        screen.onNodeWithText("A breach would stay local.").assertDoesNotExist()
        screen.onNode(hasContentDescription("Vlam, 2 of 5")).performClick()
        screen.onNodeWithText("A breach would stay local.").assertIsDisplayed()
    }

    @Test
    fun `a screen reader hears where on the ladder each step is`() {
        screen.setContent { RedactedTheme { ThreatContent(acs) {} } }
        screen.onNode(hasContentDescription("Ekhi, 4 of 5")).assertHasClickAction()
        screen.onNode(hasContentDescription("Caution, 2 of 5") and isSelected()).assertExists()
    }
}
